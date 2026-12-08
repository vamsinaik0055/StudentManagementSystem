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
import org.springframework.beans.factory.annotation.Value;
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

    @Value("${app.auth.admin-recovery-key:}")
    private String adminRecoveryKey;

    public record RegisterRequest(
            @NotBlank(message = "Username is required")
            @Size(min = 3, max = 40, message = "Username must be 3 to 40 characters")
            String username,

            @NotBlank(message = "Password is required")
            @Size(min = 4, max = 100, message = "Password must be at least 4 characters")
            String password,

            @NotBlank(message = "Role is required")
            @Pattern(regexp = "^(ADMIN|USER)$", message = "Role must be ADMIN or USER")
            String role,

            String securityQuestion,

            String securityAnswer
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

            String securityAnswer,

            String recoveryKey,

            @NotBlank(message = "New password is required")
            @Size(min = 4, max = 100, message = "New password must be at least 4 characters")
            String newPassword
    ) {
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "Current password is required")
            String currentPassword,

            @NotBlank(message = "New password is required")
            @Size(min = 4, max = 100, message = "New password must be at least 4 characters")
            String newPassword
    ) {
    }

    public record UpdateSecurityRequest(
            @NotBlank(message = "Current password is required")
            String currentPassword,

            @NotBlank(message = "Security question is required")
            @Size(max = 200, message = "Security question is too long")
            String securityQuestion,

            @NotBlank(message = "Security answer is required")
            @Size(min = 2, max = 100, message = "Security answer must be at least 2 characters")
            String securityAnswer
    ) {
    }

    private String normalizeAnswer(String answer) {
        return answer == null ? "" : answer.trim().toLowerCase();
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

        if (request.securityQuestion() != null && !request.securityQuestion().trim().isEmpty()
                && request.securityAnswer() != null && !request.securityAnswer().trim().isEmpty()) {
            user.setSecurityQuestion(request.securityQuestion().trim());
            user.setSecurityAnswerHash(
                    authTokenService.hashPassword(normalizeAnswer(request.securityAnswer()))
            );
        }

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
        boolean hasSecurityQuestion = user.getSecurityQuestion() != null
                && !user.getSecurityQuestion().isBlank()
                && user.getSecurityAnswerHash() != null;

        return ResponseEntity.ok(Map.of(
                "token", token,
                "username", user.getUsername(),
                "role", user.getRole(),
                "status", user.getStatus(),
                "isPrimaryAdmin", isPrimaryAdmin,
                "hasSecurityQuestion", hasSecurityQuestion,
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

        boolean hasSecurityQuestion = user.getSecurityQuestion() != null
                && !user.getSecurityQuestion().isBlank()
                && user.getSecurityAnswerHash() != null;
        boolean isPrimary = AuthTokenService.isPrimaryAdmin(user.getUsername());

        return ResponseEntity.ok(Map.of(
                "username", user.getUsername(),
                "role", user.getRole(),
                "hasSecurityQuestion", hasSecurityQuestion,
                "securityQuestion", hasSecurityQuestion ? user.getSecurityQuestion() : "",
                "isPrimaryAdmin", isPrimary,
                "hasRecoveryKeyConfigured", isPrimary && adminRecoveryKey != null && !adminRecoveryKey.isBlank(),
                "passwordResetRequested", user.isPasswordResetRequested()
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

        boolean isPrimary = AuthTokenService.isPrimaryAdmin(user.getUsername());
        boolean hasQuestion = user.getSecurityQuestion() != null
                && user.getSecurityAnswerHash() != null;

        boolean verified = false;
        if (hasQuestion && request.securityAnswer() != null && !request.securityAnswer().trim().isEmpty()) {
            verified = authTokenService.verifyPassword(
                    normalizeAnswer(request.securityAnswer()),
                    user.getSecurityAnswerHash()
            );
        } else if (isPrimary && adminRecoveryKey != null && !adminRecoveryKey.isBlank()
                && request.recoveryKey() != null
                && adminRecoveryKey.equals(request.recoveryKey().trim())) {
            verified = true;
        }

        if (!verified) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    hasQuestion
                            ? "Incorrect security answer. Please check and try again."
                            : "Security question is not configured for this account."
            );
        }

        user.setPasswordHash(authTokenService.hashPassword(request.newPassword()));
        user.setPasswordResetRequested(false);
        appUserRepository.save(user);

        return ResponseEntity.ok(Map.of(
                "username", user.getUsername(),
                "message", "Password reset successfully for " + user.getUsername() + "! Please log in."
        ));
    }

    @PostMapping("/forgot-password/request")
    @Transactional
    public ResponseEntity<Map<String, Object>> requestAdminPasswordReset(
            @Valid @RequestBody ForgotCheckRequest request) {

        String username = request.username().trim();
        AppUser user = appUserRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No account found with that username"
                ));

        if (AuthTokenService.isPrimaryAdmin(user.getUsername())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Primary Admin cannot request reset from another user. Use your Security Question or ADMIN_RECOVERY_KEY."
            );
        }

        user.setPasswordResetRequested(true);
        appUserRepository.save(user);

        return ResponseEntity.ok(Map.of(
                "username", user.getUsername(),
                "message", "Password reset request sent to Admin (" + AuthTokenService.PRIMARY_ADMIN_USERNAME + ")."
        ));
    }

    @PutMapping("/account/password")
    @Transactional
    public ResponseEntity<Map<String, Object>> changeOwnPassword(
            @Valid @RequestBody ChangePasswordRequest request,
            HttpServletRequest httpRequest) {

        String username = requireAuthUsername(httpRequest);
        AppUser user = appUserRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));

        if (!authTokenService.verifyPassword(request.currentPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Current password is incorrect");
        }

        user.setPasswordHash(authTokenService.hashPassword(request.newPassword()));
        user.setPasswordResetRequested(false);
        appUserRepository.save(user);

        return ResponseEntity.ok(Map.of(
                "username", user.getUsername(),
                "message", "Password updated successfully! Your username remains " + user.getUsername() + "."
        ));
    }

    @PutMapping("/account/security")
    @Transactional
    public ResponseEntity<Map<String, Object>> updateSecurityQuestion(
            @Valid @RequestBody UpdateSecurityRequest request,
            HttpServletRequest httpRequest) {

        String username = requireAuthUsername(httpRequest);
        AppUser user = appUserRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));

        if (!authTokenService.verifyPassword(request.currentPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Current password is incorrect");
        }

        user.setSecurityQuestion(request.securityQuestion().trim());
        user.setSecurityAnswerHash(
                authTokenService.hashPassword(normalizeAnswer(request.securityAnswer()))
        );
        appUserRepository.save(user);

        return ResponseEntity.ok(Map.of(
                "username", user.getUsername(),
                "securityQuestion", user.getSecurityQuestion(),
                "hasSecurityQuestion", true,
                "message", "Recovery security question saved for " + user.getUsername() + "!"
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

        boolean hasSecurityQuestion = appUserRepository.findByUsernameIgnoreCase(principal.username())
                .map(u -> u.getSecurityQuestion() != null && u.getSecurityAnswerHash() != null)
                .orElse(false);

        return ResponseEntity.ok(Map.of(
                "username", principal.username(),
                "role", principal.role(),
                "isPrimaryAdmin", AuthTokenService.isPrimaryAdmin(principal.username()),
                "hasSecurityQuestion", hasSecurityQuestion
        ));
    }

    private String requireAuthUsername(HttpServletRequest request) {
        Object attr = request.getAttribute(AuthInterceptor.ATTR_USERNAME);
        if (attr == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in first");
        }
        return attr.toString();
    }
}
