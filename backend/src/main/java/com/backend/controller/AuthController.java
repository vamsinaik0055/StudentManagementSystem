package com.backend.controller;

import com.backend.entity.AppUser;
import com.backend.repository.AppUserRepository;
import com.backend.security.AuthInterceptor;
import com.backend.security.AuthTokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(
    origins = "*",
    allowedHeaders = "*",
    methods = {
        RequestMethod.GET,
        RequestMethod.POST,
        RequestMethod.PUT,
        RequestMethod.OPTIONS
    }
)
public class AuthController {

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private AuthTokenService authTokenService;

    public record RegisterRequest(
            @NotBlank(message = "Username is required")
            @Size(min = 3, max = 40, message = "Username must be 3 to 40 characters")
            String username,

            @NotBlank(message = "Password is required")
            @Size(min = 4, max = 100, message = "Password must be at least 4 characters")
            String password,

            @NotBlank(message = "Role is required")
            @Pattern(regexp = "^(ADMIN|USER)$", message = "Role must be ADMIN or USER")
            String role
    ) {
    }

    public record LoginRequest(
            @NotBlank(message = "Username is required")
            String username,

            @NotBlank(message = "Password is required")
            String password
    ) {
    }

    public record ForgotCheckRequest(
            @NotBlank(message = "Username is required")
            String username
    ) {
    }

    public record ForgotResetRequest(
            @NotBlank(message = "Username is required")
            String username,

            @NotBlank(message = "New password is required")
            @Size(min = 4, max = 100, message = "New password must be at least 4 characters")
            String newPassword
    ) {
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "New password is required")
            @Size(min = 4, max = 100, message = "New password must be at least 4 characters")
            String newPassword
    ) {
    }

    @PostMapping("/register")
    @Transactional
    public synchronized ResponseEntity<Map<String, Object>> register(
            @Valid @RequestBody RegisterRequest request) {

        String username = request.username().trim();
        boolean isPrimaryAdmin = AuthTokenService.isPrimaryAdmin(username);
        String role = isPrimaryAdmin ? "ADMIN" : request.role().trim().toUpperCase();

        if (appUserRepository.existsByUsernameIgnoreCase(username)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Username already exists. Please choose another or log in."
            );
        }

        Long maxId = appUserRepository.findMaxId();
        long nextId = (maxId == null ? 0L : maxId) + 1L;

        String initialStatus = isPrimaryAdmin ? "APPROVED" : "PENDING";

        AppUser user = new AppUser(
                nextId,
                username,
                authTokenService.hashPassword(request.password()),
                role,
                initialStatus
        );

        AppUser saved = appUserRepository.save(user);

        String message = "APPROVED".equals(initialStatus)
                ? "Primary Admin account created! Please log in."
                : "Account registered! Waiting for Admin (" + AuthTokenService.PRIMARY_ADMIN_USERNAME
                        + ") to allow your account before you can log in.";

        return ResponseEntity.ok(Map.of(
                "username", saved.getUsername(),
                "role", saved.getRole(),
                "status", saved.getStatus(),
                "message", message
        ));
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(
            @Valid @RequestBody LoginRequest request) {

        String username = request.username().trim();
        AppUser user = appUserRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Invalid username or password"
                ));

        if (!authTokenService.verifyPassword(request.password(), user.getPasswordHash())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid username or password"
            );
        }

        boolean isPrimaryAdmin = AuthTokenService.isPrimaryAdmin(user.getUsername());
        if (isPrimaryAdmin && (!"ADMIN".equalsIgnoreCase(user.getRole())
                || !"APPROVED".equalsIgnoreCase(user.getStatus()))) {
            user.setRole("ADMIN");
            user.setStatus("APPROVED");
            user = appUserRepository.save(user);
        }

        if ("PENDING".equalsIgnoreCase(user.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Your account is pending Admin approval. Please ask an Admin to allow your account."
            );
        }

        if ("REJECTED".equalsIgnoreCase(user.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Your account was blocked or rejected by an Admin."
            );
        }

        String token = authTokenService.createToken(user.getUsername(), user.getRole());

        return ResponseEntity.ok(Map.of(
                "token", token,
                "username", user.getUsername(),
                "role", user.getRole(),
                "status", user.getStatus(),
                "isPrimaryAdmin", isPrimaryAdmin,
                "message", "Login successful"
        ));
    }

    @PostMapping("/forgot-password/check")
    public ResponseEntity<Map<String, Object>> checkForgotPassword(
            @Valid @RequestBody ForgotCheckRequest request) {

        String username = request.username().trim();
        AppUser user = appUserRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No account found with that username"
                ));

        return ResponseEntity.ok(Map.of(
                "username", user.getUsername(),
                "role", user.getRole()
        ));
    }

    @PostMapping("/forgot-password/reset")
    @Transactional
    public ResponseEntity<Map<String, Object>> resetPassword(
            @Valid @RequestBody ForgotResetRequest request) {

        String username = request.username().trim();
        AppUser user = appUserRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No account found with that username"
                ));

        user.setPasswordHash(authTokenService.hashPassword(request.newPassword()));
        if (AuthTokenService.isPrimaryAdmin(user.getUsername())) {
            user.setRole("ADMIN");
            user.setStatus("APPROVED");
        }
        appUserRepository.save(user);

        return ResponseEntity.ok(Map.of(
                "username", user.getUsername(),
                "message", "Password changed successfully for " + user.getUsername()
                        + "! You can now log in with your new password."
        ));
    }

    @PutMapping("/change-password")
    @Transactional
    public ResponseEntity<Map<String, Object>> changePasswordAfterLogin(
            @Valid @RequestBody ChangePasswordRequest request,
            HttpServletRequest httpRequest) {

        Object attr = httpRequest.getAttribute(AuthInterceptor.ATTR_USERNAME);
        if (attr == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in first");
        }

        AppUser user = appUserRepository.findByUsernameIgnoreCase(attr.toString())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Account not found"
                ));

        user.setPasswordHash(authTokenService.hashPassword(request.newPassword()));
        if (AuthTokenService.isPrimaryAdmin(user.getUsername())) {
            user.setRole("ADMIN");
            user.setStatus("APPROVED");
        }
        appUserRepository.save(user);

        return ResponseEntity.ok(Map.of(
                "username", user.getUsername(),
                "message", "Password updated successfully for " + user.getUsername()
                        + "! Your username remains unchanged."
        ));
    }

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> currentUser(
            @RequestHeader(value = "Authorization", required = false) String header) {

        if (header == null || !header.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not logged in");
        }
        AuthTokenService.AuthUserPrincipal principal =
                authTokenService.parseAndValidateToken(header.substring(7).trim());
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired session");
        }

        return ResponseEntity.ok(Map.of(
                "username", principal.username(),
                "role", principal.role(),
                "isPrimaryAdmin", AuthTokenService.isPrimaryAdmin(principal.username())
        ));
    }
}
