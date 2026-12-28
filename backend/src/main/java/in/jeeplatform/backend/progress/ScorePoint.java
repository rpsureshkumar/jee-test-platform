package in.jeeplatform.backend.progress;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** One submitted attempt: the total and each subject, as marks and as a percentage of the maximum. */
public record ScorePoint(long attemptId, long testId, String testTitle, Instant submittedAt, BigDecimal marks,
        BigDecimal maxMarks, BigDecimal percentage, List<SubjectScorePoint> subjects) {
}
