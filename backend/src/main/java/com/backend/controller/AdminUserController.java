package com.backend.controller;

import com.backend.entity.AppUser;
import com.backend.repository.AppUserRepository;
import com.backend.security.AuthInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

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

    private String requireAdminUsername(HttpServletRequest request) {
        Object role = request.getAttribute(AuthInterceptor.ATTR_ROLE);
        Object username = request.getAttribute(AuthInterceptor.ATTR_USERNAME);
        if (username == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        if (role == null || !"ADMIN".equalsIgnoreCase(role.toString())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only ADMIN can manage user permissions");
        }
        return username.toString();
    }

    @GetMapping
    public List<AppUser> getAllUsers(HttpServletRequest request) {
        requireAdminUsername(request);
        return appUserRepository.findAllByOrderByIdDesc();
    }

    @GetMapping("/pending-count")
    public Map<String, Long> getPendingCount(HttpServletRequest request) {
        requireAdminUsername(request);
        return Map.of("pendingCount", appUserRepository.countByStatusIgnoreCase("PENDING"));
    }

    @PutMapping("/{id}/approve")
    @Transactional
    public AppUser approveUser(@PathVariable Long id, HttpServletRequest request) {
        requireAdminUsername(request);
        AppUser user = appUserRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        user.setStatus("APPROVED");
        return appUserRepository.save(user);
    }

    @PutMapping("/{id}/reject")
    @Transactional
    public AppUser rejectUser(@PathVariable Long id, HttpServletRequest request) {
        String adminUsername = requireAdminUsername(request);
        AppUser user = appUserRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (user.getUsername().equalsIgnoreCase(adminUsername)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot block your own account");
        }
        user.setStatus("REJECTED");
        return appUserRepository.save(user);
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Map<String, String>> deleteUser(@PathVariable Long id, HttpServletRequest request) {
        String adminUsername = requireAdminUsername(request);
        AppUser user = appUserRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (user.getUsername().equalsIgnoreCase(adminUsername)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot delete your own account");
        }
        appUserRepository.delete(user);
        return ResponseEntity.ok(Map.of("message", "User deleted successfully"));
    }
}
