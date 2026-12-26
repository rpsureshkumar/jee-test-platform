package in.jeeplatform.backend.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SignInRequest(
        @NotBlank(message = "is required") @Size(max = 254, message = "is too long") String email,
        @NotBlank(message = "is required") @Size(max = 200, message = "is too long") String password) {
}
