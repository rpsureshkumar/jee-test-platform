package in.jeeplatform.backend.livetest;

import java.time.OffsetDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Times carry an offset; the admin screen sends Asia/Kolkata (+05:30). */
public record LiveTestRequest(
        @NotNull(message = "Test is required") Long testId,
        @NotBlank(message = "Title is required")
        @Size(max = 200, message = "Title must be 200 characters or fewer")
        String title,
        @NotNull(message = "Start time is required") OffsetDateTime startTime,
        @NotNull(message = "End time is required") OffsetDateTime endTime) {
}
