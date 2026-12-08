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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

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
    void registerUserCreatesPendingAccountAndAdminIsApproved() throws Exception {
        when(appUserRepository.existsByUsernameIgnoreCase("normaluser")).thenReturn(false);
        when(appUserRepository.existsByUsernameIgnoreCase("adminuser")).thenReturn(false);
        when(appUserRepository.findMaxId()).thenReturn(0L, 1L);
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"normaluser\",\"password\":\"pass123\",\"role\":\"USER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("normaluser"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.status").value("PENDING"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"adminuser\",\"password\":\"pass123\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("adminuser"))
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
    void loginBlocksPendingUserUntilAdminApproves() throws Exception {
        String hash = authTokenService.hashPassword("secret123");
        AppUser pendingUser = new AppUser(2L, "pending1", hash, "USER", "PENDING");
        when(appUserRepository.findByUsernameIgnoreCase("pending1")).thenReturn(Optional.of(pendingUser));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"pending1\",\"password\":\"secret123\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(
                        "Your account is pending Admin approval. Please ask an Admin to allow your account."));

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
    void adminEndpointsAllowApprovingUsersAndBlockNonAdmin() throws Exception {
        AppUser pending = new AppUser(2L, "student_user", "hash", "USER", "PENDING");
        when(appUserRepository.findAllByOrderByIdDesc()).thenReturn(List.of(pending));
        when(appUserRepository.findById(2L)).thenReturn(Optional.of(pending));
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));

        // USER role is forbidden
        mockMvc.perform(get("/api/admin/users")
                        .requestAttr(AuthInterceptor.ATTR_USERNAME, "regular")
                        .requestAttr(AuthInterceptor.ATTR_ROLE, "USER"))
                .andExpect(status().isForbidden());

        // ADMIN can list and approve
        mockMvc.perform(get("/api/admin/users")
                        .requestAttr(AuthInterceptor.ATTR_USERNAME, "admin")
                        .requestAttr(AuthInterceptor.ATTR_ROLE, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PENDING"));

        mockMvc.perform(put("/api/admin/users/2/approve")
                        .requestAttr(AuthInterceptor.ATTR_USERNAME, "admin")
                        .requestAttr(AuthInterceptor.ATTR_ROLE, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void adminCanFetchStudentsForSpecificUser() throws Exception {
        AppUser user = new AppUser(2L, "mahendra", "hash", "USER", "APPROVED");
        Student s = new Student(1L, "Ravi", "Kumar", "ravi@example.com", "9876543210", "Java", "CSE", 21);
        s.setOwnerUsername("mahendra");

        when(appUserRepository.findById(2L)).thenReturn(Optional.of(user));
        when(studentRepository.findByOwnerUsernameIgnoreCaseOrderByIdDesc("mahendra")).thenReturn(List.of(s));

        mockMvc.perform(get("/api/admin/users/2/students")
                        .requestAttr(AuthInterceptor.ATTR_USERNAME, "admin")
                        .requestAttr(AuthInterceptor.ATTR_ROLE, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.username").value("mahendra"))
                .andExpect(jsonPath("$.students[0].firstName").value("Ravi"));
    }

    @Test
    void interceptorValidatesBearerTokenAndSetsAttributes() {
        AuthInterceptor interceptor = new AuthInterceptor(authTokenService);
        String token = authTokenService.createToken("vamsi", "ADMIN");

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/students");
        req.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse res = new MockHttpServletResponse();

        assertTrue(interceptor.preHandle(req, res, new Object()));
        assertEquals("vamsi", req.getAttribute(AuthInterceptor.ATTR_USERNAME));
        assertEquals("ADMIN", req.getAttribute(AuthInterceptor.ATTR_ROLE));

        MockHttpServletRequest unauthReq = new MockHttpServletRequest("GET", "/api/students");
        assertThrows(ResponseStatusException.class,
                () -> interceptor.preHandle(unauthReq, res, new Object()));
    }

    @Test
    void meEndpointValidatesToken() throws Exception {
        String token = authTokenService.createToken("vamsi", "ADMIN");

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("vamsi"))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }
}
