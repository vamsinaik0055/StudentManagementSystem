package com.backend.controller;

import com.backend.entity.AppUser;
import com.backend.repository.AppUserRepository;
import com.backend.security.AuthTokenService;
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

    @PostMapping("/register")
    @Transactional
    public synchronized ResponseEntity<Map<String, Object>> register(
            @Valid @RequestBody RegisterRequest request) {

        String username = request.username().trim();
        String role = request.role().trim().toUpperCase();

        if (appUserRepository.existsByUsernameIgnoreCase(username)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Username already exists. Please choose another or log in."
            );
        }

        Long maxId = appUserRepository.findMaxId();
        long nextId = (maxId == null ? 0L : maxId) + 1L;

        AppUser user = new AppUser(
                nextId,
                username,
                authTokenService.hashPassword(request.password()),
                role
        );
        AppUser saved = appUserRepository.save(user);
        String token = authTokenService.createToken(saved.getUsername(), saved.getRole());

        return ResponseEntity.ok(Map.of(
                "token", token,
                "username", saved.getUsername(),
                "role", saved.getRole(),
                "message", "Registration successful"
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

        String token = authTokenService.createToken(user.getUsername(), user.getRole());
        return ResponseEntity.ok(Map.of(
                "token", token,
                "username", user.getUsername(),
                "role", user.getRole(),
                "message", "Login successful"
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
                "role", principal.role()
        ));
    }
}
