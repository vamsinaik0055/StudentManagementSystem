package com.backend.security;

import com.backend.entity.AppUser;
import com.backend.repository.AppUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Optional;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String ATTR_USERNAME = "authUsername";
    public static final String ATTR_ROLE = "authRole";

    private final AuthTokenService authTokenService;

    @Autowired(required = false)
    private AppUserRepository appUserRepository;

    public AuthInterceptor(AuthTokenService authTokenService) {
        this.authTokenService = authTokenService;
    }

    @Override
    public boolean preHandle(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler) {

        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }

        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Please log in to access student records"
            );
        }

        String token = header.substring(7).trim();
        AuthTokenService.AuthUserPrincipal principal = authTokenService.parseAndValidateToken(token);
        if (principal == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Session expired or invalid. Please log in again."
            );
        }

        String effectiveRole = principal.role();
        if (appUserRepository != null) {
            Optional<AppUser> userOpt = appUserRepository.findByUsernameIgnoreCase(principal.username());
            if (userOpt.isEmpty()) {
                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Account no longer exists. Please register or log in again."
                );
            }
            AppUser user = userOpt.get();
            if (!"APPROVED".equalsIgnoreCase(user.getStatus())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Your account does not have Admin approval."
                );
            }
            effectiveRole = user.getRole();
        }

        request.setAttribute(ATTR_USERNAME, principal.username());
        request.setAttribute(ATTR_ROLE, effectiveRole);
        return true;
    }
}
