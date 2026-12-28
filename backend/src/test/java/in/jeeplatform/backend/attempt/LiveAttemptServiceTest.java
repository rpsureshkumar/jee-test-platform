package in.jeeplatform.backend.attempt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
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
import in.jeeplatform.backend.scoring.ScoringService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class LiveAttemptServiceTest {

    // 09:00 to 12:00 Indian time.
    private static final Instant WINDOW_START = Instant.parse("2031-01-10T03:30:00Z");
    private static final Instant WINDOW_END = Instant.parse("2031-01-10T06:30:00Z");

    private final AttemptRepository repository = mock(AttemptRepository.class);
    private final ConsentService consentService = mock(ConsentService.class);
    private final ScoringService scoringService = mock(ScoringService.class);

    @Test
    void startingAtTwentyPastNineEndsTheAttemptAtTheWindowEnd() {
        AttemptService service = serviceAt("2031-01-10T03:50:00Z");
        givenLiveTest();
        when(repository.findByLiveTest(7, 3)).thenReturn(Optional.empty());
        when(repository.insertLive(7, 1, 3, Instant.parse("2031-01-10T03:50:00Z"), WINDOW_END)).thenReturn(50L);
        when(repository.findOwned(50, 7)).thenReturn(Optional.of(attempt("IN_PROGRESS")));
        givenEmptyAttemptContent();

        AttemptService.StartResult result = service.startLive(7, 3);

        assertTrue(result.created());
        assertEquals(WINDOW_END, result.attempt().endsAt());
        assertEquals(160 * 60, result.attempt().secondsRemaining());
    }

    @Test
    void startingBeforeTheStartTimeIsRefusedWithTheStartTime() {
        AttemptService service = serviceAt("2031-01-10T03:25:00Z");
        givenLiveTest();
        when(repository.findByLiveTest(7, 3)).thenReturn(Optional.empty());

        LiveTestWindowException exception = assertThrows(LiveTestWindowException.class,
                () -> service.startLive(7, 3));

        assertEquals("This test starts at 09:00", exception.getMessage());
        verify(repository, never()).insertLive(anyLong(), anyLong(), anyLong(), any(), any());
    }

    @Test
    void startingAfterTheEndTimeIsRefused() {
        AttemptService service = serviceAt("2031-01-10T06:31:00Z");
        givenLiveTest();
        when(repository.findByLiveTest(7, 3)).thenReturn(Optional.empty());

        LiveTestWindowException exception = assertThrows(LiveTestWindowException.class,
                () -> service.startLive(7, 3));

        assertEquals("This test has ended", exception.getMessage());
        verify(repository, never()).insertLive(anyLong(), anyLong(), anyLong(), any(), any());
    }

    @Test
    void startingExactlyAtTheEndTimeIsRefused() {
        AttemptService service = serviceAt("2031-01-10T06:30:00Z");
        givenLiveTest();
        when(repository.findByLiveTest(7, 3)).thenReturn(Optional.empty());

        assertThrows(LiveTestWindowException.class, () -> service.startLive(7, 3));
    }

    @Test
    void startingExactlyAtTheStartTimeIsAllowed() {
        AttemptService service = serviceAt("2031-01-10T03:30:00Z");
        givenLiveTest();
        when(repository.findByLiveTest(7, 3)).thenReturn(Optional.empty());
        when(repository.insertLive(7, 1, 3, WINDOW_START, WINDOW_END)).thenReturn(50L);
        when(repository.findOwned(50, 7)).thenReturn(Optional.of(attempt("IN_PROGRESS")));
        givenEmptyAttemptContent();

        assertTrue(service.startLive(7, 3).created());
    }

    @Test
    void reopeningARunningAttemptAfterTheEndResumesItWithoutInserting() {
        AttemptService service = serviceAt("2031-01-10T06:31:00Z");
        givenLiveTest();
        when(repository.findByLiveTest(7, 3)).thenReturn(Optional.of(attempt("IN_PROGRESS")));
        givenEmptyAttemptContent();

        AttemptService.StartResult result = service.startLive(7, 3);

        assertFalse(result.created());
        assertEquals(0, result.attempt().secondsRemaining());
        verify(repository, never()).insertLive(anyLong(), anyLong(), anyLong(), any(), any());
    }

    @Test
    void startingAgainAfterSubmittingIsRefused() {
        AttemptService service = serviceAt("2031-01-10T04:00:00Z");
        givenLiveTest();
        when(repository.findByLiveTest(7, 3)).thenReturn(Optional.of(attempt("SUBMITTED")));

        AttemptClosedException exception = assertThrows(AttemptClosedException.class,
                () -> service.startLive(7, 3));

        assertEquals("You have already submitted this test", exception.getMessage());
    }

    @Test
    void startingWithoutConsentIsForbidden() {
        AttemptService service = serviceAt("2031-01-10T04:00:00Z");
        when(consentService.hasActiveConsent(7)).thenReturn(false);

        ConsentException exception = assertThrows(ConsentException.class, () -> service.startLive(7, 3));

        assertEquals(HttpStatus.FORBIDDEN, exception.status());
    }

    @Test
    void anUnknownLiveTestIsNotFound() {
        AttemptService service = serviceAt("2031-01-10T04:00:00Z");
        when(consentService.hasActiveConsent(7)).thenReturn(true);
        when(repository.findLiveTest(3)).thenReturn(Optional.empty());

        assertThrows(AttemptNotFoundException.class, () -> service.startLive(7, 3));
    }

    private AttemptService serviceAt(String instant) {
        return new AttemptService(repository, consentService, new AnswerValidator(), scoringService,
                Clock.fixed(Instant.parse(instant), ZoneOffset.UTC));
    }

    private void givenLiveTest() {
        when(consentService.hasActiveConsent(7)).thenReturn(true);
        when(repository.findLiveTest(3))
                .thenReturn(Optional.of(new AttemptRepository.LiveTestRow(3, 1, WINDOW_START, WINDOW_END)));
    }

    private void givenEmptyAttemptContent() {
        when(repository.findQuestions(1)).thenReturn(List.of());
        when(repository.findResponses(50)).thenReturn(List.of());
    }

    private static AttemptRepository.AttemptRow attempt(String status) {
        return new AttemptRepository.AttemptRow(50, 7, 1, "Live paper", status,
                Instant.parse("2031-01-10T03:50:00Z"), WINDOW_END);
    }
}
