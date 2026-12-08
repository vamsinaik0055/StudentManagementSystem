package com.backend.controller;

import com.backend.entity.AppUser;
import com.backend.entity.Student;
import com.backend.repository.AppUserRepository;
import com.backend.repository.StudentRepository;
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

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/users")
@CrossOrigin(
    origins = "*",
    allowedHeaders = "*",
    methods = {
        RequestMethod.GET,
        RequestMethod.PUT,
        RequestMethod.DELETE,
        RequestMethod.OPTIONS
    }
)
public class AdminUserController {

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired(required = false)
    private StudentRepository studentRepository;

    @Autowired
    private AuthTokenService authTokenService;

    public record AdminUserSummary(
            Long id,
            String username,
            String role,
            String status,
            Instant createdAt,
            long studentCount,
            boolean primaryAdmin,
            boolean passwordResetRequested
    ) {
    }

    public record RoleUpdateRequest(
            @NotBlank(message = "Role is required")
            @Pattern(regexp = "^(ADMIN|USER)$", message = "Role must be ADMIN or USER")
            String role
    ) {
    }

    public record AdminPasswordResetRequest(
            @NotBlank(message = "New password is required")
            @Size(min = 4, max = 100, message = "New password must be at least 4 characters")
            String newPassword
    ) {
    }

    private String requirePrimaryAdmin(HttpServletRequest request) {
        Object role = request.getAttribute(AuthInterceptor.ATTR_ROLE);
        Object username = request.getAttribute(AuthInterceptor.ATTR_USERNAME);
        if (username == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        String userStr = username.toString();
        if (role == null || !"ADMIN".equalsIgnoreCase(role.toString())
                || !AuthTokenService.isPrimaryAdmin(userStr)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only " + AuthTokenService.PRIMARY_ADMIN_USERNAME + " can manage account permissions"
            );
        }
        return userStr;
    }

    private void ensureNotProtectedPrimaryAdmin(AppUser targetUser) {
        if (AuthTokenService.isPrimaryAdmin(targetUser.getUsername())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "The primary admin account (" + AuthTokenService.PRIMARY_ADMIN_USERNAME
                            + ") is protected and cannot be blocked, demoted, or deleted."
            );
        }
    }

    @GetMapping
    public List<AdminUserSummary> getAllUsers(HttpServletRequest request) {
        requirePrimaryAdmin(request);
        List<AppUser> users = appUserRepository.findAllByOrderByIdDesc();
        Map<String, Long> countMap = new HashMap<>();
        if (studentRepository != null) {
            for (Object[] row : studentRepository.countStudentsGroupedByOwner()) {
                if (row != null && row[0] != null && row[1] != null) {
                    countMap.put(row[0].toString().toLowerCase(), ((Number) row[1]).longValue());
                }
            }
        }
        return users.stream()
                .map(u -> new AdminUserSummary(
                        u.getId(),
                        u.getUsername(),
                        u.getRole(),
                        u.getStatus(),
                        u.getCreatedAt(),
                        countMap.getOrDefault(u.getUsername().toLowerCase(), 0L),
                        AuthTokenService.isPrimaryAdmin(u.getUsername()),
                        u.isPasswordResetRequested()
                ))
                .toList();
    }

    @GetMapping("/{id}/students")
    public Map<String, Object> getUserStudents(@PathVariable Long id, HttpServletRequest request) {
        requirePrimaryAdmin(request);
        AppUser user = appUserRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        List<Student> students = studentRepository != null
                ? studentRepository.findByOwnerUsernameIgnoreCaseOrderByIdDesc(user.getUsername())
                : List.of();

        return Map.of(
                "user", new AdminUserSummary(
                        user.getId(),
                        user.getUsername(),
                        user.getRole(),
                        user.getStatus(),
                        user.getCreatedAt(),
                        students.size(),
                        AuthTokenService.isPrimaryAdmin(user.getUsername()),
                        user.isPasswordResetRequested()
                ),
                "students", students
        );
    }

    @GetMapping("/pending-count")
    public Map<String, Long> getPendingCount(HttpServletRequest request) {
        requirePrimaryAdmin(request);
        return Map.of("pendingCount", appUserRepository.countByStatusIgnoreCase("PENDING"));
    }

    @PutMapping("/{id}/approve")
    @Transactional
    public AppUser approveUser(@PathVariable Long id, HttpServletRequest request) {
        requirePrimaryAdmin(request);
        AppUser user = appUserRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        user.setStatus("APPROVED");
        return appUserRepository.save(user);
    }

    @PutMapping("/{id}/reject")
    @Transactional
    public AppUser rejectUser(@PathVariable Long id, HttpServletRequest request) {
        requirePrimaryAdmin(request);
        AppUser user = appUserRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        ensureNotProtectedPrimaryAdmin(user);
        user.setStatus("REJECTED");
        return appUserRepository.save(user);
    }

    @PutMapping("/{id}/role")
    @Transactional
    public AppUser updateUserRole(
            @PathVariable Long id,
            @Valid @RequestBody RoleUpdateRequest body,
            HttpServletRequest request) {

        requirePrimaryAdmin(request);
        AppUser user = appUserRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        ensureNotProtectedPrimaryAdmin(user);
        user.setRole(body.role().trim().toUpperCase());
        return appUserRepository.save(user);
    }

    @PutMapping("/{id}/password")
    @Transactional
    public ResponseEntity<Map<String, String>> resetUserPassword(
            @PathVariable Long id,
            @Valid @RequestBody AdminPasswordResetRequest body,
            HttpServletRequest request) {

        requirePrimaryAdmin(request);
        AppUser user = appUserRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        ensureNotProtectedPrimaryAdmin(user);
        user.setPasswordHash(authTokenService.hashPassword(body.newPassword()));
        user.setPasswordResetRequested(false);
        appUserRepository.save(user);
        return ResponseEntity.ok(Map.of(
                "username", user.getUsername(),
                "message", "Password reset successfully for " + user.getUsername() + " (username unchanged)."
        ));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Map<String, String>> deleteUser(@PathVariable Long id, HttpServletRequest request) {
        requirePrimaryAdmin(request);
        AppUser user = appUserRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        ensureNotProtectedPrimaryAdmin(user);
        appUserRepository.delete(user);
        return ResponseEntity.ok(Map.of("message", "User deleted successfully"));
    }
}
