package in.jeeplatform.backend.livetest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Ranks and scores of a finished live test. Rows carry display names only, never emails or student ids.
 * A student hidden from the leaderboard appears only in their own view.
 */
public record LiveTestLeaderboardResponse(long liveTestId, String title, int participantCount,
        List<Entry> entries) {

    public record Entry(int rank, String displayName, BigDecimal totalMarks, int wrongAnswers,
            Map<String, BigDecimal> subjectMarks, boolean self) {
    }
}
