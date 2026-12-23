package com.ccmms.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ccmms.support.IntegrationTestSupport;
import java.time.Instant;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class PasswordResetTest extends IntegrationTestSupport {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("/reset-password\\?token=([A-Za-z0-9_-]+)");

    @MockitoBean
    private JavaMailSender mailSender;

    @Test
    void forgotAndResetPasswordRequiresCsrfAndAllowsLoginWithNewPassword() throws Exception {
        String username = unique("pwreset");
        AppUser user = createUserEntity(username, "OldPass123!", Role.STUDENT, true);
        user.setEmail("student.reset@pilot.edu");
        userRepository.saveAndFlush(user);

        MockHttpSession oldSession = login(username, "OldPass123!");

        // CSRF is still enforced on public password-reset endpoints.
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", username))))
                .andExpect(status().isForbidden());

        postJsonNoSession("/api/auth/forgot-password", Map.of("username", username.toUpperCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(
                        "If an active account with a registered email matches that username, "
                                + "a password reset link has been sent."));

        ArgumentCaptor<SimpleMailMessage> mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        SimpleMailMessage sent = mailCaptor.getValue();
        assertThat(sent.getTo()).containsExactly("student.reset@pilot.edu");
        String body = sent.getText();
        assertThat(body).isNotNull();

        Matcher matcher = TOKEN_PATTERN.matcher(body);
        assertThat(matcher.find()).isTrue();
        String rawToken = matcher.group(1);

        // Database stores only the SHA-256 hash, never the raw token.
        String tokenHash = PasswordResetService.sha256Hex(rawToken);
        PasswordResetToken stored = passwordResetTokenRepository.findByTokenHashForUpdate(tokenHash).orElseThrow();
        assertThat(stored.getUserId()).isEqualTo(user.getId());
        assertThat(stored.getTokenHash()).isNotEqualTo(rawToken);
        assertThat(stored.getUsedAt()).isNull();

        // Weak password is rejected without consuming the token.
        postJsonNoSession("/api/auth/reset-password", Map.of("token", rawToken, "newPassword", "short1"))
                .andExpect(status().isBadRequest());

        // Valid reset succeeds, clears mustChangePassword, and invalidates existing sessions.
        postJsonNoSession("/api/auth/reset-password", Map.of("token", rawToken, "newPassword", "FreshPass123!"))
                .andExpect(status().isNoContent());

        getJson("/api/auth/me", oldSession).andExpect(status().isUnauthorized());

        // Token cannot be replayed.
        postJsonNoSession("/api/auth/reset-password", Map.of("token", rawToken, "newPassword", "AnotherPass123!"))
                .andExpect(status().isBadRequest());

        // User can sign in with the new password without needing a temporary-password change.
        MockHttpSession newSession = login(username, "FreshPass123!");
        getJson("/api/auth/me", newSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(false));
    }

    @Test
    void unknownInactiveOrNoEmailAccountsDoNotSendMailOrLeakState() throws Exception {
        clearInvocations(mailSender);

        String inactiveUser = unique("inactive");
        AppUser inactive = createUserEntity(inactiveUser, "ValidPass123!", Role.CLASS_MENTOR, false, false);
        inactive.setEmail("inactive@pilot.edu");
        userRepository.saveAndFlush(inactive);

        String noEmailUser = unique("noemail");
        createUserEntity(noEmailUser, "ValidPass123!", Role.CLASS_MENTOR, false);

        postJsonNoSession("/api/auth/forgot-password", Map.of("username", "does.not.exist"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").isNotEmpty());
        postJsonNoSession("/api/auth/forgot-password", Map.of("username", inactiveUser))
                .andExpect(status().isOk());
        postJsonNoSession("/api/auth/forgot-password", Map.of("username", noEmailUser))
                .andExpect(status().isOk());

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void expiredTokenAndDeactivatedUserCannotResetPassword() throws Exception {
        String username = unique("expired");
        AppUser user = createUserEntity(username, "OldPass123!", Role.CLASS_MENTOR, false);
        user.setEmail("mentor.exp@pilot.edu");
        userRepository.saveAndFlush(user);

        String expiredRaw = "expired-token-value-12345";
        PasswordResetToken expired = new PasswordResetToken(
                user.getId(),
                PasswordResetService.sha256Hex(expiredRaw),
                Instant.now().minusSeconds(60));
        passwordResetTokenRepository.saveAndFlush(expired);

        postJsonNoSession("/api/auth/reset-password", Map.of("token", expiredRaw, "newPassword", "FreshPass123!"))
                .andExpect(status().isBadRequest());

        String validRaw = "valid-token-value-67890";
        PasswordResetToken activeToken = new PasswordResetToken(
                user.getId(),
                PasswordResetService.sha256Hex(validRaw),
                Instant.now().plusSeconds(600));
        passwordResetTokenRepository.saveAndFlush(activeToken);

        user.setActive(false);
        userRepository.saveAndFlush(user);

        postJsonNoSession("/api/auth/reset-password", Map.of("token", validRaw, "newPassword", "FreshPass123!"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void forgotPasswordIsRateLimited() throws Exception {
        String username = unique("ratelimitfp");
        for (int i = 0; i < LoginAttemptService.MAX_FAILURES; i++) {
            postJsonNoSession("/api/auth/forgot-password", Map.of("username", username))
                    .andExpect(status().isOk());
        }
        postJsonNoSession("/api/auth/forgot-password", Map.of("username", username))
                .andExpect(status().isTooManyRequests());
    }
}
