package com.backend.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

@Entity
@Table(name = "app_users")
public class AppUser {

    @Id
    private Long id;

    @NotBlank(message = "Username is required")
    @Size(min = 3, max = 40, message = "Username must be 3 to 40 characters")
    @Column(nullable = false, unique = true, length = 40)
    private String username;

    @JsonIgnore
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @NotBlank(message = "Role is required")
    @Pattern(regexp = "^(ADMIN|USER)$", message = "Role must be ADMIN or USER")
    @Column(nullable = false, length = 20)
    private String role;

    @Column(nullable = false, length = 20)
    private String status = "PENDING";

    @Column(name = "security_question", length = 200)
    private String securityQuestion;

    @JsonIgnore
    @Column(name = "security_answer_hash")
    private String securityAnswerHash;

    @Column(name = "password_reset_requested")
    private Boolean passwordResetRequested = false;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public AppUser() {
    }

    public AppUser(Long id, String username, String passwordHash, String role, String status) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.status = status;
        this.passwordResetRequested = false;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getSecurityQuestion() {
        return securityQuestion;
    }

    public void setSecurityQuestion(String securityQuestion) {
        this.securityQuestion = securityQuestion;
    }

    public String getSecurityAnswerHash() {
        return securityAnswerHash;
    }

    public void setSecurityAnswerHash(String securityAnswerHash) {
        this.securityAnswerHash = securityAnswerHash;
    }

    public boolean isPasswordResetRequested() {
        return Boolean.TRUE.equals(passwordResetRequested);
    }

    public void setPasswordResetRequested(Boolean passwordResetRequested) {
        this.passwordResetRequested = Boolean.TRUE.equals(passwordResetRequested);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
