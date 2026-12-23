package com.ccmms.identity;

import com.ccmms.audit.AuditService;
import com.ccmms.common.security.SecurityMetricsService;
import com.ccmms.identity.IdentityDtos.ForgotPasswordRequest;
import com.ccmms.identity.IdentityDtos.ForgotPasswordResponse;
import com.ccmms.identity.IdentityDtos.ResetPasswordRequest;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String GENERIC_SENT_MESSAGE =
            "If an active account with a registered email matches that username, "
                    + "a password reset link has been sent.";

    private final AppUserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptService loginAttemptService;
    private final AuditService auditService;
    private final SecurityMetricsService securityMetricsService;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String mailFrom;
    private final String resetBaseUrl;
    private final long tokenTtlMinutes;

    public PasswordResetService(
            AppUserRepository userRepository,
            PasswordResetTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            LoginAttemptService loginAttemptService,
            AuditService auditService,
            SecurityMetricsService securityMetricsService,
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${app.mail.from:no-reply@campusmentor.local}") String mailFrom,
            @Value("${app.mail.reset-base-url:http://localhost:5173}") String resetBaseUrl,
            @Value("${app.mail.reset-token-ttl-minutes:30}") long tokenTtlMinutes) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.loginAttemptService = loginAttemptService;
        this.auditService = auditService;
        this.securityMetricsService = securityMetricsService;
        this.mailSenderProvider = mailSenderProvider;
        this.mailFrom = mailFrom;
        this.resetBaseUrl = resetBaseUrl;
        this.tokenTtlMinutes = Math.max(5L, tokenTtlMinutes);
    }

    @Transactional
    public ForgotPasswordResponse requestReset(
            ForgotPasswordRequest request, HttpServletRequest httpRequest) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (!isConfigured(mailSender)) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Password reset email is not configured on this server. "
                            + "Contact your administrator to issue a temporary password.");
        }

        String username = CcmmsUserDetailsService.normalize(request.username());
        String attemptKey = loginAttemptService.key(httpRequest.getRemoteAddr(), "forgot:" + username);
        if (loginAttemptService.isBlocked(attemptKey)) {
            securityMetricsService.recordRateLimitedLogin();
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many password reset requests. Try again later.");
        }
        loginAttemptService.onFailure(attemptKey);

        userRepository.findByUsernameIgnoreCase(username)
                .filter(AppUser::isActive)
                .filter(user -> user.getEmail() != null && !user.getEmail().isBlank())
                .ifPresent(user -> issueAndEmailToken(user, mailSender));

        return new ForgotPasswordResponse(GENERIC_SENT_MESSAGE);
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request, HttpServletRequest httpRequest) {
        String attemptKey = loginAttemptService.key(httpRequest.getRemoteAddr(), "reset");
        if (loginAttemptService.isBlocked(attemptKey)) {
            securityMetricsService.recordRateLimitedLogin();
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many invalid password reset attempts. Try again later.");
        }

        String newPassword = request.newPassword();
        if (!PasswordSupport.isStrong(newPassword)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password must be at least 10 characters and include letters and digits");
        }

        Instant now = Instant.now();
        String tokenHash = sha256Hex(request.token().trim());
        PasswordResetToken token = tokenRepository.findByTokenHashForUpdate(tokenHash).orElse(null);
        if (token == null || token.getUsedAt() != null || token.getExpiresAt().isBefore(now)) {
            loginAttemptService.onFailure(attemptKey);
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This password reset link is invalid or has expired. Request a new one.");
        }

        AppUser user = userRepository.findByIdForUpdate(token.getUserId()).orElse(null);
        if (user == null || !user.isActive()) {
            loginAttemptService.onFailure(attemptKey);
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This password reset link is invalid or has expired. Request a new one.");
        }

        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "New password must differ from your current password");
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(false);
        user.bumpCredentialVersion();
        userRepository.save(user);

        token.setUsedAt(now);
        tokenRepository.save(token);
        tokenRepository.markAllUnusedUsedByUserId(user.getId(), now);

        loginAttemptService.onSuccess(attemptKey);
        loginAttemptService.onSuccess(loginAttemptService.key(httpRequest.getRemoteAddr(), user.getUsername()));

        auditService.record(
                "USER_PASSWORD_RESET_SELF",
                "APP_USER",
                user.getId().toString(),
                null,
                Map.of("username", user.getUsername(), "mustChangePassword", false),
                "Password reset via email link");
    }

    private void issueAndEmailToken(AppUser user, JavaMailSender mailSender) {
        Instant now = Instant.now();
        tokenRepository.markAllUnusedUsedByUserId(user.getId(), now);

        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String tokenHash = sha256Hex(rawToken);

        tokenRepository.save(new PasswordResetToken(
                user.getId(),
                tokenHash,
                now.plus(Duration.ofMinutes(tokenTtlMinutes))));

        String normalizedBase = resetBaseUrl.endsWith("/")
                ? resetBaseUrl.substring(0, resetBaseUrl.length() - 1)
                : resetBaseUrl;
        String resetUrl = normalizedBase + "/reset-password?token=" + rawToken;

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(user.getEmail().trim());
        message.setSubject("CampusMentor password reset");
        message.setText("""
                Hello %s,

                A password reset was requested for your CampusMentor account (%s).

                Open this link within %d minutes to set a new password:
                %s

                If you cannot open the link directly, go to %s/reset-password and paste this reset code:
                %s

                If you did not request this reset, you can ignore this email. Your existing password remains unchanged.
                """.formatted(
                user.getFullName(),
                user.getUsername(),
                tokenTtlMinutes,
                resetUrl,
                normalizedBase,
                rawToken));

        try {
            mailSender.send(message);
            auditService.record(
                    "USER_PASSWORD_RESET_REQUESTED",
                    "APP_USER",
                    user.getId().toString(),
                    null,
                    Map.of("username", user.getUsername()),
                    "Password reset email sent to registered address");
        } catch (MailException ex) {
            log.warn("Failed to send password reset email for user {}", user.getId(), ex);
        }
    }

    private static boolean isConfigured(JavaMailSender mailSender) {
        if (mailSender == null) {
            return false;
        }
        if (mailSender instanceof JavaMailSenderImpl impl) {
            return impl.getHost() != null && !impl.getHost().isBlank();
        }
        return true;
    }

    static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }
}
