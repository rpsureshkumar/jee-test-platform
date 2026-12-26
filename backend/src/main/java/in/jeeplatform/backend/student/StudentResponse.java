package in.jeeplatform.backend.student;

import java.time.Instant;

public record StudentResponse(long id, String displayName, String email, TargetExam targetExam, int targetYear,
        String parentName, String parentEmail, String parentPhone, String status, String plan,
        boolean mustChangePassword, boolean hiddenFromLeaderboard, boolean consented, String consentStatus,
        Instant consentedAt) {
}
