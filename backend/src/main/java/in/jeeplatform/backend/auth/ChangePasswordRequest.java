package in.jeeplatform.backend.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank(message = "Enter your current password")
        @Size(max = 200, message = "Current password is too long") String currentPassword,
        @NotBlank(message = "Use at least 10 characters")
        @Size(min = 10, message = "Use at least 10 characters")
        @Size(max = 72, message = "Use at most 72 characters") String newPassword) {
}
