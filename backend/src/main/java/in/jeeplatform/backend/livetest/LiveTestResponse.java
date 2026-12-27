package in.jeeplatform.backend.livetest;

import java.time.OffsetDateTime;

public record LiveTestResponse(
        long id,
        long testId,
        String testKind,
        int durationMinutes,
        String title,
        OffsetDateTime startTime,
        OffsetDateTime endTime,
        String status,
        int invitedStudentCount) {
}
