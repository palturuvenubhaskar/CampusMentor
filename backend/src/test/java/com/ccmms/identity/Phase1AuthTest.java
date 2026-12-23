package com.ccmms.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ccmms.support.IntegrationTestSupport;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

class Phase1AuthTest extends IntegrationTestSupport {

    private ResultActions postLogin(String username, String password, boolean withCsrf) throws Exception {
        var builder = post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("username", username, "password", password)));
        if (withCsrf) {
            withCsrf(builder);
        }
        return mockMvc.perform(builder);
    }

    @Test
    void csrfEndpointSetsReadableCookieAndReturnsToken() throws Exception {
        mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andExpect(cookie().httpOnly("XSRF-TOKEN", false))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"));
    }

    @Test
    void loginRequiresCsrfAndValidCredentials() throws Exception {
        String username = unique("faculty");
        createUserEntity(username, "ValidPass123!", Role.CLASS_MENTOR, false);

        postLogin(username, "ValidPass123!", false).andExpect(status().isForbidden());
        postLogin(username, "WrongPass123!", true)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid username or password"));
        postLogin(username.toUpperCase(), "ValidPass123!", true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.role").value("CLASS_MENTOR"))
                .andExpect(jsonPath("$.mustChangePassword").value(false));
    }

    @Test
    void loginIsRateLimitedAfterRepeatedFailures() throws Exception {
        String username = unique("ratelimit");
        createUserEntity(username, "ValidPass123!", Role.CLASS_MENTOR, false);
        for (int i = 0; i < 5; i++) {
            postLogin(username, "WrongPass123!", true).andExpect(status().isUnauthorized());
        }
        postLogin(username, "ValidPass123!", true).andExpect(status().isTooManyRequests());
    }

    @Test
    void inactiveAccountCannotSignIn() throws Exception {
        String username = unique("inactive");
        createUserEntity(username, "ValidPass123!", Role.CLASS_MENTOR, false, false);
        postLogin(username, "ValidPass123!", true).andExpect(status().isUnauthorized());
    }

    @Test
    void meAndLogout() throws Exception {
        String username = unique("logout");
        createUserEntity(username, "ValidPass123!", Role.CLASS_MENTOR, false);
        MockHttpSession session = login(username, "ValidPass123!");

        getJson("/api/auth/me", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username));

        postJson("/api/auth/logout", null, session).andExpect(status().isNoContent());
        assertThatThrownBy(() -> session.getAttribute("SPRING_SECURITY_CONTEXT"))
                .isInstanceOf(IllegalStateException.class);
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void temporaryPasswordMustBeChangedBeforeUsingOtherEndpoints() throws Exception {
        String username = unique("temp");
        createUserEntity(username, "TempPass123!", Role.CLASS_MENTOR, true);
        MockHttpSession session = login(username, "TempPass123!");

        getJson("/api/auth/me", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true));

        getJson("/api/mentor/class", session)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Password change required"));

        postJson("/api/auth/change-password",
                Map.of("currentPassword", "WrongCurrent1!", "newPassword", "NewPassword123!"), session)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Current password is incorrect"));

        postJson("/api/auth/change-password",
                Map.of("currentPassword", "TempPass123!", "newPassword", "short1"), session)
                .andExpect(status().isBadRequest());

        postJson("/api/auth/change-password",
                Map.of("currentPassword", "TempPass123!", "newPassword", "NewPassword123!"), session)
                .andExpect(status().isNoContent());

        getJson("/api/auth/me", session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(false));

        postLogin(username, "TempPass123!", true).andExpect(status().isUnauthorized());
        login(username, "NewPassword123!");
    }

    @Test
    void deactivationInvalidatesExistingSession() throws Exception {
        String username = unique("deactivate");
        AppUser user = createUserEntity(username, "ValidPass123!", Role.CLASS_MENTOR, false);
        MockHttpSession session = login(username, "ValidPass123!");

        getJson("/api/auth/me", session).andExpect(status().isOk());

        AppUser managed = userRepository.findById(user.getId()).orElseThrow();
        managed.setActive(false);
        managed.bumpCredentialVersion();
        userRepository.saveAndFlush(managed);

        getJson("/api/auth/me", session).andExpect(status().isUnauthorized());
    }

    @Test
    void adminPasswordResetInvalidatesSessionsAndForcesChange() throws Exception {
        String adminName = unique("admin");
        createUserEntity(adminName, "AdminPass123!", Role.ADMIN, false);
        MockHttpSession adminSession = login(adminName, "AdminPass123!");

        String facultyName = unique("reset");
        AppUser faculty = createUserEntity(facultyName, "OldPass123!", Role.CLASS_MENTOR, false);
        MockHttpSession facultySession = login(facultyName, "OldPass123!");
        getJson("/api/auth/me", facultySession).andExpect(status().isOk());

        MvcResult resetResult = postJson("/api/admin/users/" + faculty.getId() + "/reset-password", null, adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.temporaryPassword").isNotEmpty())
                .andReturn();
        String tempPassword = readJson(resetResult).get("temporaryPassword").asText();

        getJson("/api/auth/me", facultySession).andExpect(status().isUnauthorized());

        postLogin(facultyName, "OldPass123!", true).andExpect(status().isUnauthorized());

        MockHttpSession newSession = login(facultyName, tempPassword);
        getJson("/api/auth/me", newSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true));
    }

    @Test
    void forgotPasswordReturnsServiceUnavailableWhenMailIsUnconfigured() throws Exception {
        postJsonNoSession("/api/auth/forgot-password", Map.of("username", "someone"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value(
                        "Password reset email is not configured on this server. "
                                + "Contact your administrator to issue a temporary password."));
    }
}
