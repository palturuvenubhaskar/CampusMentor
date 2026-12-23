package com.ccmms.common.security;

import com.ccmms.identity.AppUser;
import com.ccmms.identity.AppUserRepository;
import com.ccmms.identity.CcmmsUserDetailsService;
import com.ccmms.identity.CcmmsUserPrincipal;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Enforces account state and credential version on every authenticated request.
 * Deactivation or a password reset/change invalidates existing sessions.
 */
@Component
public class ActiveUserFilter extends OncePerRequestFilter {

    private static final Set<String> TEMP_PASSWORD_ALLOWED_PATHS = Set.of(
            "/api/auth/me", "/api/auth/change-password", "/api/auth/logout", "/api/auth/csrf");

    private final AppUserRepository userRepository;
    private final ObjectMapper objectMapper;

    public ActiveUserFilter(AppUserRepository userRepository, ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof CcmmsUserPrincipal principal) {
            AppUser user = userRepository.findById(principal.userId()).orElse(null);
            if (user == null || !user.isActive()
                    || user.getCredentialVersion() != principal.credentialVersion()) {
                invalidate(request);
                if (isPublicPath(request)) {
                    filterChain.doFilter(request, response);
                    return;
                }
                SecurityErrorWriter.write(response, objectMapper, HttpStatus.UNAUTHORIZED,
                        "Authentication required", request.getRequestURI());
                return;
            }
            if (user.isMustChangePassword()
                    && !TEMP_PASSWORD_ALLOWED_PATHS.contains(request.getRequestURI())) {
                SecurityErrorWriter.write(response, objectMapper, HttpStatus.FORBIDDEN,
                        "Password change required", request.getRequestURI());
                return;
            }
            // Keep the principal in sync with profile fields changed by an admin.
            if (!principal.fullName().equals(user.getFullName())) {
                CcmmsUserPrincipal refreshed = CcmmsUserDetailsService.toPrincipal(user);
                SecurityContextHolder.getContext().setAuthentication(
                        UsernamePasswordAuthenticationToken.authenticated(
                                refreshed, null, refreshed.getAuthorities()));
            }
        }
        filterChain.doFilter(request, response);
    }

    private static boolean isPublicPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String method = request.getMethod();
        return ("GET".equals(method) && ("/api/health".equals(uri) || "/api/auth/csrf".equals(uri)))
                || ("POST".equals(method) && (
                        "/api/auth/login".equals(uri)
                                || "/api/auth/logout".equals(uri)
                                || "/api/auth/forgot-password".equals(uri)
                                || "/api/auth/reset-password".equals(uri)));
    }

    private static void invalidate(HttpServletRequest request) {
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }
}
