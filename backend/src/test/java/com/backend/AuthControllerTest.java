package com.backend;

import com.backend.controller.AuthController;
import com.backend.entity.AppUser;
import com.backend.exception.GlobalExceptionHandler;
import com.backend.repository.AppUserRepository;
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

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    private MockMvc mockMvc;

    @Mock
    private AppUserRepository appUserRepository;

    @Spy
    private AuthTokenService authTokenService = new AuthTokenService("test-jwt-secret-key-2026");

    @InjectMocks
    private AuthController authController;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(authController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void registerCreatesUserAndReturnsToken() throws Exception {
        when(appUserRepository.existsByUsernameIgnoreCase("vamsi")).thenReturn(false);
        when(appUserRepository.findMaxId()).thenReturn(0L);
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));

        String body = "{\"username\":\"vamsi\",\"password\":\"pass123\",\"role\":\"ADMIN\"}";

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("vamsi"))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void registerRejectsDuplicateUsername() throws Exception {
        when(appUserRepository.existsByUsernameIgnoreCase("vamsi")).thenReturn(true);

        String body = "{\"username\":\"vamsi\",\"password\":\"pass123\",\"role\":\"USER\"}";

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void loginVerifiesPasswordAndReturnsToken() throws Exception {
        String hash = authTokenService.hashPassword("secret123");
        AppUser user = new AppUser(1L, "vamsi", hash, "USER");
        when(appUserRepository.findByUsernameIgnoreCase("vamsi")).thenReturn(Optional.of(user));

        String body = "{\"username\":\"vamsi\",\"password\":\"secret123\"}";

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("vamsi"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void loginRejectsWrongPassword() throws Exception {
        String hash = authTokenService.hashPassword("secret123");
        AppUser user = new AppUser(1L, "vamsi", hash, "USER");
        when(appUserRepository.findByUsernameIgnoreCase("vamsi")).thenReturn(Optional.of(user));

        String body = "{\"username\":\"vamsi\",\"password\":\"wrongpass\"}";

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());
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
