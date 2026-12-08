package com.backend;

import com.backend.controller.AdminUserController;
import com.backend.controller.AuthController;
import com.backend.entity.AppUser;
import com.backend.entity.Student;
import com.backend.exception.GlobalExceptionHandler;
import com.backend.repository.AppUserRepository;
import com.backend.repository.StudentRepository;
import com.backend.security.AuthInterceptor;
import com.backend.security.AuthTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    private static final String PRIMARY = AuthTokenService.PRIMARY_ADMIN_USERNAME;

    private MockMvc mockMvc;

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private StudentRepository studentRepository;

    @Spy
    private AuthTokenService authTokenService = new AuthTokenService("test-jwt-secret-key-2026");

    @InjectMocks
    private AuthController authController;

    @InjectMocks
    private AdminUserController adminUserController;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(authController, adminUserController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void registerRequiresApprovalForAllNonPrimaryAccountsIncludingAdminRole() throws Exception {
        when(appUserRepository.existsByUsernameIgnoreCase("normaluser")).thenReturn(false);
        when(appUserRepository.existsByUsernameIgnoreCase("otheradmin")).thenReturn(false);
        when(appUserRepository.existsByUsernameIgnoreCase(PRIMARY)).thenReturn(false);
        when(appUserRepository.findMaxId()).thenReturn(0L, 1L, 2L);
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"normaluser\",\"password\":\"pass123\",\"role\":\"USER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"otheradmin\",\"password\":\"pass123\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.status").value("PENDING"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + PRIMARY + "\",\"password\":\"pass123\",\"role\":\"USER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void registerRejectsDuplicateUsername() throws Exception {
        when(appUserRepository.existsByUsernameIgnoreCase("vamsi")).thenReturn(true);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"vamsi\",\"password\":\"pass123\",\"role\":\"USER\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void loginBlocksPendingUserUntilPrimaryAdminApproves() throws Exception {
        String hash = authTokenService.hashPassword("secret123");
        AppUser pendingUser = new AppUser(2L, "pending1", hash, "USER", "PENDING");
        when(appUserRepository.findByUsernameIgnoreCase("pending1")).thenReturn(Optional.of(pendingUser));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"pending1\",\"password\":\"secret123\"}"))
                .andExpect(status().isForbidden());

        pendingUser.setStatus("APPROVED");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"pending1\",\"password\":\"secret123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    void loginRejectsWrongPassword() throws Exception {
        String hash = authTokenService.hashPassword("secret123");
        AppUser user = new AppUser(1L, "vamsi", hash, "USER", "APPROVED");
        when(appUserRepository.findByUsernameIgnoreCase("vamsi")).thenReturn(Optional.of(user));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"vamsi\",\"password\":\"wrongpass\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void onlyPrimaryAdminCanManagePermissionsAndCannotBeDeletedOrBlocked() throws Exception {
        AppUser primary = new AppUser(1L, PRIMARY, "hash", "ADMIN", "APPROVED");
        AppUser otherAdmin = new AppUser(2L, "otheradmin", "hash", "ADMIN", "APPROVED");
        when(appUserRepository.findAllByOrderByIdDesc()).thenReturn(List.of(otherAdmin, primary));
        when(appUserRepository.findById(1L)).thenReturn(Optional.of(primary));
        when(appUserRepository.findById(2L)).thenReturn(Optional.of(otherAdmin));
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));

        // Non-primary ADMIN cannot access /api/admin/users
        mockMvc.perform(get("/api/admin/users")
                        .requestAttr(AuthInterceptor.ATTR_USERNAME, "otheradmin")
                        .requestAttr(AuthInterceptor.ATTR_ROLE, "ADMIN"))
                .andExpect(status().isForbidden());

        // Primary ADMIN can access, change role, and delete other ADMIN
        mockMvc.perform(get("/api/admin/users")
                        .requestAttr(AuthInterceptor.ATTR_USERNAME, PRIMARY)
                        .requestAttr(AuthInterceptor.ATTR_ROLE, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[1].primaryAdmin").value(true));

        mockMvc.perform(put("/api/admin/users/2/role")
                        .requestAttr(AuthInterceptor.ATTR_USERNAME, PRIMARY)
                        .requestAttr(AuthInterceptor.ATTR_ROLE, "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"USER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("USER"));

        // Primary admin account itself cannot be deleted, blocked, or demoted
        mockMvc.perform(delete("/api/admin/users/1")
                        .requestAttr(AuthInterceptor.ATTR_USERNAME, PRIMARY)
                        .requestAttr(AuthInterceptor.ATTR_ROLE, "ADMIN"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/admin/users/1/reject")
                        .requestAttr(AuthInterceptor.ATTR_USERNAME, PRIMARY)
                        .requestAttr(AuthInterceptor.ATTR_ROLE, "ADMIN"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/admin/users/2")
                        .requestAttr(AuthInterceptor.ATTR_USERNAME, PRIMARY)
                        .requestAttr(AuthInterceptor.ATTR_ROLE, "ADMIN"))
                .andExpect(status().isOk());
        verify(appUserRepository, times(1)).delete(otherAdmin);
    }

    @Test
    void primaryAdminCanFetchStudentsForSpecificUser() throws Exception {
        AppUser user = new AppUser(2L, "mahendra", "hash", "USER", "APPROVED");
        Student s = new Student(1L, "Ravi", "Kumar", "ravi@example.com", "9876543210", "Java", "CSE", 21);
        s.setOwnerUsername("mahendra");

        when(appUserRepository.findById(2L)).thenReturn(Optional.of(user));
        when(studentRepository.findByOwnerUsernameIgnoreCaseOrderByIdDesc("mahendra")).thenReturn(List.of(s));

        mockMvc.perform(get("/api/admin/users/2/students")
                        .requestAttr(AuthInterceptor.ATTR_USERNAME, PRIMARY)
                        .requestAttr(AuthInterceptor.ATTR_ROLE, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.username").value("mahendra"))
                .andExpect(jsonPath("$.students[0].firstName").value("Ravi"));
    }

    @Test
    void interceptorValidatesBearerTokenAndSetsAttributes() {
        AuthInterceptor interceptor = new AuthInterceptor(authTokenService);
        String token = authTokenService.createToken(PRIMARY, "ADMIN");

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/students");
        req.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse res = new MockHttpServletResponse();

        assertTrue(interceptor.preHandle(req, res, new Object()));
        assertEquals(PRIMARY, req.getAttribute(AuthInterceptor.ATTR_USERNAME));
        assertEquals("ADMIN", req.getAttribute(AuthInterceptor.ATTR_ROLE));

        MockHttpServletRequest unauthReq = new MockHttpServletRequest("GET", "/api/students");
        assertThrows(ResponseStatusException.class,
                () -> interceptor.preHandle(unauthReq, res, new Object()));
    }

    @Test
    void meEndpointValidatesToken() throws Exception {
        String token = authTokenService.createToken(PRIMARY, "ADMIN");

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(PRIMARY))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.isPrimaryAdmin").value(true));
    }

    @Test
    void forgotPasswordResetsPasswordDirectlyWithoutOldPasswordKeepingSameUsername() throws Exception {
        AppUser user = new AppUser(3L, "rahul", authTokenService.hashPassword("oldpass"), "USER", "APPROVED");

        when(appUserRepository.findByUsernameIgnoreCase("rahul")).thenReturn(Optional.of(user));
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(post("/api/auth/forgot-password/check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"rahul\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("rahul"))
                .andExpect(jsonPath("$.role").value("USER"));

        mockMvc.perform(post("/api/auth/forgot-password/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"rahul\",\"newPassword\":\"newpass123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("rahul"));

        assertTrue(authTokenService.verifyPassword("newpass123", user.getPasswordHash()));
        assertEquals("rahul", user.getUsername());
        assertEquals("USER", user.getRole());
    }

    @Test
    void forgotPasswordAllowsPrimaryAdminToChangePasswordKeepingUsernameAndRole() throws Exception {
        AppUser primaryAdmin = new AppUser(1L, PRIMARY, authTokenService.hashPassword("adminpass"), "ADMIN", "APPROVED");
        when(appUserRepository.findByUsernameIgnoreCase(PRIMARY)).thenReturn(Optional.of(primaryAdmin));
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(post("/api/auth/forgot-password/check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + PRIMARY + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(PRIMARY))
                .andExpect(jsonPath("$.role").value("ADMIN"));

        mockMvc.perform(post("/api/auth/forgot-password/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + PRIMARY + "\",\"newPassword\":\"newAdmin910\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(PRIMARY));

        assertTrue(authTokenService.verifyPassword("newAdmin910", primaryAdmin.getPasswordHash()));
        assertEquals(PRIMARY, primaryAdmin.getUsername());
        assertEquals("ADMIN", primaryAdmin.getRole());
        assertEquals("APPROVED", primaryAdmin.getStatus());
    }

    @Test
    void authenticatedUserCanChangePasswordAfterLoginKeepingSameUsername() throws Exception {
        AppUser user = new AppUser(5L, "lakshmi", authTokenService.hashPassword("oldpass"), "USER", "APPROVED");
        when(appUserRepository.findByUsernameIgnoreCase("lakshmi")).thenReturn(Optional.of(user));
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(put("/api/auth/change-password")
                        .requestAttr(AuthInterceptor.ATTR_USERNAME, "lakshmi")
                        .requestAttr(AuthInterceptor.ATTR_ROLE, "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPassword\":\"updatedPass9\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("lakshmi"));

        assertTrue(authTokenService.verifyPassword("updatedPass9", user.getPasswordHash()));
        assertEquals("lakshmi", user.getUsername());
        assertEquals("USER", user.getRole());
    }
}
