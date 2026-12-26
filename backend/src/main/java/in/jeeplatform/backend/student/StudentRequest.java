package in.jeeplatform.backend.student;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Fields the admin enters for a student; used for both adding and editing. */
public record StudentRequest(
        @NotBlank(message = "Display name is required")
        @Size(min = 2, max = 40, message = "Display name must be 2 to 40 characters") String displayName,
        @NotBlank(message = "Email is required")
        @Email(message = "Email is not valid")
        @Size(max = 254, message = "Email is too long") String email,
        @NotNull(message = "Target exam is required") TargetExam targetExam,
        @NotNull(message = "Target year is required")
        @Min(value = 2020, message = "Target year is not valid")
        @Max(value = 2100, message = "Target year is not valid") Integer targetYear,
        @NotBlank(message = "Parent name is required")
        @Size(max = 100, message = "Parent name is too long") String parentName,
        @NotBlank(message = "Parent email is required")
        @Email(message = "Parent email is not valid")
        @Size(max = 254, message = "Parent email is too long") String parentEmail,
        @Pattern(regexp = "^\\+?[0-9 ]{7,15}$", message = "Parent phone is not valid") String parentPhone,
        /** Left out (null) means keep the current setting. */
        Boolean hiddenFromLeaderboard) {
}
