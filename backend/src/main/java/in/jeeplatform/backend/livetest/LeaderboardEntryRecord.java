package in.jeeplatform.backend.livetest;

import java.math.BigDecimal;
import java.util.Map;

/** One submitted attempt with its scores, before ranks are assigned. */
record LeaderboardEntryRecord(long studentId, String displayName, boolean hidden, BigDecimal totalMarks,
        int wrongAnswers, Map<String, BigDecimal> subjectMarks) {
}
