package in.jeeplatform.backend.livetest;

import java.time.Instant;

record LiveTestRecord(long id, long testId, String testKind, int durationMinutes, String title, Instant startsAt,
        Instant endsAt, int invitedStudentCount) {
}
