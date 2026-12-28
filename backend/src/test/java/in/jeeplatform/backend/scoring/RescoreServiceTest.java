package in.jeeplatform.backend.scoring;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class RescoreServiceTest {

    private static final String REASON = "Question made a bonus";

    private final ScoringService scoringService = mock(ScoringService.class);
    private final RescoreService service = new RescoreService(scoringService);

    @Test
    void oneFailingAttemptIsCountedAndTheOthersStillGetRescored() {
        when(scoringService.findSubmittedAttemptIds("q-x")).thenReturn(List.of(1L, 2L, 3L));
        doThrow(new IllegalStateException("broken data")).when(scoringService).rescoreAttempt(2L, "q-x", REASON);

        RescoreSummary summary = service.rescore(Map.of("q-x", REASON));

        assertThat(summary.rescored()).isEqualTo(2);
        assertThat(summary.failed()).isEqualTo(1);
        assertThat(summary.message()).isEqualTo("1 attempt could not be re-scored");
        verify(scoringService).rescoreAttempt(eq(1L), eq("q-x"), eq(REASON));
        verify(scoringService).rescoreAttempt(eq(3L), eq("q-x"), eq(REASON));
    }

    @Test
    void severalFailuresUseThePluralMessage() {
        when(scoringService.findSubmittedAttemptIds("q-x")).thenReturn(List.of(1L, 2L));
        doThrow(new IllegalStateException("broken data")).when(scoringService).rescoreAttempt(1L, "q-x", REASON);
        doThrow(new IllegalStateException("broken data")).when(scoringService).rescoreAttempt(2L, "q-x", REASON);

        assertThat(service.rescore(Map.of("q-x", REASON)).message()).isEqualTo("2 attempts could not be re-scored");
    }

    @Test
    void noChangedKeysMeansNothingToDoAndNoMessage() {
        RescoreSummary summary = service.rescore(Map.of());

        assertThat(summary.rescored()).isZero();
        assertThat(summary.message()).isNull();
    }
}
