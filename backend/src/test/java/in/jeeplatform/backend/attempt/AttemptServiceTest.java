package in.jeeplatform.backend.attempt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import in.jeeplatform.backend.consent.ConsentException;
import in.jeeplatform.backend.consent.ConsentService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class AttemptServiceTest {

    private static final Instant NOW = Instant.parse("2031-01-10T04:00:00Z");

    private final AttemptRepository repository = mock(AttemptRepository.class);
    private final ConsentService consentService = mock(ConsentService.class);
    private final AttemptService service = new AttemptService(repository, consentService,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void startingWithoutConsentIsForbiddenAndCreatesNothing() {
        when(consentService.hasActiveConsent(7)).thenReturn(false);

        ConsentException exception = assertThrows(ConsentException.class, () -> service.startOrResume(7, 1));

        assertEquals(HttpStatus.FORBIDDEN, exception.status());
        assertEquals("Your parent's consent is needed before your first test", exception.getMessage());
        verify(repository, never()).insert(anyLong(), anyLong(), any(), any());
    }

    @Test
    void startingCreatesAnAttemptEndingAfterTheTestDuration() {
        when(consentService.hasActiveConsent(7)).thenReturn(true);
        when(repository.findTest(1)).thenReturn(Optional.of(new AttemptRepository.TestRow(1, 180)));
        when(repository.findInProgress(7, 1)).thenReturn(Optional.empty());
        when(repository.insert(7, 1, NOW, NOW.plusSeconds(180 * 60))).thenReturn(50L);
        when(repository.findOwned(50, 7)).thenReturn(Optional.of(row(50)));
        when(repository.findQuestions(1)).thenReturn(List.of());
        when(repository.findResponses(50)).thenReturn(List.of());

        AttemptService.StartResult result = service.startOrResume(7, 1);

        assertTrue(result.created());
        assertEquals(NOW.plusSeconds(180 * 60), result.attempt().endsAt());
    }

    @Test
    void startingWhileAnAttemptIsRunningReturnsItWithoutInserting() {
        when(consentService.hasActiveConsent(7)).thenReturn(true);
        when(repository.findTest(1)).thenReturn(Optional.of(new AttemptRepository.TestRow(1, 180)));
        when(repository.findInProgress(7, 1)).thenReturn(Optional.of(row(50)));
        when(repository.findQuestions(1)).thenReturn(List.of());
        when(repository.findResponses(50)).thenReturn(List.of());

        AttemptService.StartResult result = service.startOrResume(7, 1);

        assertFalse(result.created());
        assertEquals(50, result.attempt().id());
        verify(repository, never()).insert(anyLong(), anyLong(), any(), any());
    }

    @Test
    void secondsRemainingNeverGoesBelowZero() {
        when(repository.findOwned(50, 7)).thenReturn(Optional.of(new AttemptRepository.AttemptRow(50, 7, 1, "Paper",
                "IN_PROGRESS", NOW.minusSeconds(7200), NOW.minusSeconds(60))));
        when(repository.findQuestions(1)).thenReturn(List.of());
        when(repository.findResponses(50)).thenReturn(List.of());

        assertEquals(0, service.getAttempt(7, 50).secondsRemaining());
    }

    @Test
    void anAttemptOfAnotherStudentIsNotFound() {
        when(repository.findOwned(50, 8)).thenReturn(Optional.empty());

        assertThrows(AttemptNotFoundException.class, () -> service.getAttempt(8, 50));
    }

    private static long anyLong() {
        return org.mockito.ArgumentMatchers.anyLong();
    }

    private static AttemptRepository.AttemptRow row(long id) {
        return new AttemptRepository.AttemptRow(id, 7, 1, "Paper", "IN_PROGRESS", NOW, NOW.plusSeconds(180 * 60));
    }
}
