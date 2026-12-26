package in.jeeplatform.backend.consent;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ConsentRequest(
        @NotBlank(message = "Parent name is required")
        @Size(max = 100, message = "Parent name is too long") String parentName) {
}
