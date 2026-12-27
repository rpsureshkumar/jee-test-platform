package in.jeeplatform.backend.attempt;

import java.time.Instant;
import java.util.List;

public record AttemptResponse(long id, long testId, String testTitle, String status, Instant startedAt,
        Instant endsAt, Instant serverNow, long secondsRemaining, List<AttemptQuestionResponse> questions,
        List<SavedResponse> responses) {
}
