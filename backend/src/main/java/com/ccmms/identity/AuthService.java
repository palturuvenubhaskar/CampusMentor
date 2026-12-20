package com.ccmms.identity;

import com.ccmms.audit.AuditService;
import com.ccmms.common.security.SecurityMetricsService;
import com.ccmms.identity.IdentityDtos.ChangePasswordRequest;
import com.ccmms.identity.IdentityDtos.LoginRequest;
import com.ccmms.identity.IdentityDtos.SessionUserDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptService loginAttemptService;
    private final AccessScopeService accessScopeService;
    private final AuditService auditService;
    private final SecurityMetricsService securityMetricsService;

    public AuthService(
            AuthenticationManager authenticationManager,
            SecurityContextRepository securityContextRepository,
            AppUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            LoginAttemptService loginAttemptService,
            AccessScopeService accessScopeService,
            AuditService auditService,
            SecurityMetricsService securityMetricsService) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.loginAttemptService = loginAttemptService;
        this.accessScopeService = accessScopeService;
        this.auditService = auditService;
        this.securityMetricsService = securityMetricsService;
    }

    @Transactional
    public SessionUserDto login(
            LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        String username = CcmmsUserDetailsService.normalize(request.username());
        String attemptKey = loginAttemptService.key(httpRequest.getRemoteAddr(), username);
        if (loginAttemptService.isBlocked(attemptKey)) {
            securityMetricsService.recordRateLimitedLogin();
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS, "Too many failed sign-in attempts. Try again later.");
        }
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, request.password()));
        } catch (AuthenticationException ex) {
            loginAttemptService.onFailure(attemptKey);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        loginAttemptService.onSuccess(attemptKey);

        AppUser user = userRepository.findByUsernameIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Invalid username or password"));
        CcmmsUserPrincipal principal = CcmmsUserDetailsService.toPrincipal(user);

        // Session fixation protection: never reuse a pre-login session id.
        HttpSession existing = httpRequest.getSession(false);
        if (existing != null) {
            existing.invalidate();
        }
        httpRequest.getSession(true);

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);
        return accessScopeService.toSessionUser(user);
    }

    public void logout(HttpServletRequest httpRequest) {
        SecurityContextHolder.clearContext();
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    @Transactional
    public void changePassword(
            ChangePasswordRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        AppUser user = accessScopeService.currentUser();
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        String newPassword = request.newPassword();
        if (!PasswordSupport.isStrong(newPassword)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Password must be at least 10 characters and include letters and digits");
        }
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "New password must differ from your current password");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(false);
        user.bumpCredentialVersion();
        userRepository.save(user);
        auditService.record(
                "USER_PASSWORD_CHANGED", "APP_USER", user.getId().toString(),
                null, Map.of("username", user.getUsername()), "Password changed by user");

        // Keep this session valid with the new credential version; other sessions are invalidated.
        CcmmsUserPrincipal refreshed = CcmmsUserDetailsService.toPrincipal(user);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(refreshed, null, refreshed.getAuthorities()));
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);
    }

    @Transactional(readOnly = true)
    public SessionUserDto currentSession() {
        return accessScopeService.toSessionUser(accessScopeService.currentUser());
    }
}
