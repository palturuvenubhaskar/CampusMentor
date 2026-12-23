package com.ccmms.identity;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class IdentityDtos {

    private IdentityDtos() {
    }

    public record LoginRequest(
            @NotBlank @Size(max = 60) String username,
            @NotBlank @Size(max = 200) String password) {
    }

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 10, max = 100) String newPassword) {
    }

    public record ForgotPasswordRequest(
            @NotBlank @Size(max = 60) String username) {
    }

    public record ForgotPasswordResponse(String message) {
    }

    public record ResetPasswordRequest(
            @NotBlank @Size(max = 200) String token,
            @NotBlank @Size(min = 10, max = 100) String newPassword) {
    }

    public record CsrfResponse(String token, String headerName) {
    }

    public record SessionUserDto(
            UUID userId,
            String username,
            String fullName,
            String email,
            Role role,
            boolean mustChangePassword,
            UUID departmentId,
            String departmentName,
            UUID classSectionId,
            String classSectionName) {
    }

    public record UserDto(
            UUID id,
            String username,
            String fullName,
            String email,
            Role role,
            boolean active,
            boolean mustChangePassword,
            String employeeCode,
            String designation,
            UUID departmentId,
            String departmentName,
            UUID classSectionId,
            String classSectionName,
            UUID hodDepartmentId,
            String hodDepartmentName,
            Instant createdAt) {
    }

    public record CreateUserRequest(
            @NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{3,60}$",
                    message = "Username must be 3-60 characters using letters, digits, dot, underscore, or hyphen")
            String username,
            @NotBlank @Size(max = 150) String fullName,
            @Email @Size(max = 200) String email,
            @NotNull Role role,
            @NotBlank @Size(max = 30) String employeeCode,
            @Size(max = 100) String designation,
            @NotNull UUID departmentId,
            Boolean active) {
    }

    public record UpdateUserRequest(
            @NotBlank @Size(max = 150) String fullName,
            @Email @Size(max = 200) String email,
            @NotBlank @Size(max = 30) String employeeCode,
            @Size(max = 100) String designation,
            @NotNull UUID departmentId) {
    }

    public record CreatedUserResponse(UserDto user, String temporaryPassword) {
    }

    public record TemporaryPasswordResponse(String temporaryPassword) {
    }
}
