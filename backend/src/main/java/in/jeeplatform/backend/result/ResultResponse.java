package in.jeeplatform.backend.result;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import tools.jackson.databind.JsonNode;

/** A student's result for one submitted attempt: totals, subject and section breakdown, and every question. */
public record ResultResponse(long attemptId, String testTitle, String status, Instant submittedAt,
        Long liveTestId, BigDecimal marks, Breakdown total, List<SubjectResult> subjects, List<QuestionResult> questions) {

    /** Counts for a group of questions. Accuracy is a percentage of attempted questions answered fully right. */
    public record Breakdown(int questionCount, int correct, int wrong, int partial, int unattempted,
            BigDecimal accuracy, int timeSpentSeconds, BigDecimal secondsPerQuestion) {
    }

    public record SectionResult(long sectionId, String name, BigDecimal marks, Breakdown breakdown) {
    }

    public record SubjectResult(String subject, BigDecimal marks, Breakdown breakdown,
            List<SectionResult> sections) {
    }

    public record QuestionResult(long questionId, String questionKey, long sectionId, String section,
            int position, String subject, String type, String stem, JsonNode options, JsonNode myResponse,
            JsonNode correctAnswer, String outcome, BigDecimal marks, int timeSpentSeconds, String solution) {
    }
}
