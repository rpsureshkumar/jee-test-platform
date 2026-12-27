package in.jeeplatform.backend.paper;

import java.util.List;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChapterTestRequest(
        @NotBlank(message = "Subject is required") String subject,
        @NotEmpty(message = "Choose 1 to 5 chapters")
        @Size(max = 5, message = "Choose 1 to 5 chapters")
        List<@NotBlank(message = "Chapter must not be blank") String> chapters,
        @NotNull(message = "Question count is required") Integer questionCount,
        @NotNull(message = "Pattern is required") ExamPattern pattern) {

    /** Null is reported by the not-null rule above, so it passes here. */
    @AssertTrue(message = "Question count must be 10, 20 or 30")
    boolean isQuestionCountSupported() {
        return questionCount == null || questionCount == 10 || questionCount == 20 || questionCount == 30;
    }
}
