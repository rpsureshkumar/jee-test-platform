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
import java.util.Map;
import java.util.Optional;

import in.jeeplatform.backend.consent.ConsentException;
import in.jeeplatform.backend.consent.ConsentService;
import in.jeeplatform.backend.scoring.ScoringService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.ObjectMapper;

class AttemptServiceTest {

    private static final Instant NOW = Instant.parse("2031-01-10T04:00:00Z");

    private static final ObjectMapper JSON = new ObjectMapper();

    private final AttemptRepository repository = mock(AttemptRepository.class);
    private final ConsentService consentService = mock(ConsentService.class);
    private final ScoringService scoringService = mock(ScoringService.class);
    private final AttemptService service = new AttemptService(repository, consentService, new AnswerValidator(),
            scoringService, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void savingAnAnswerStoresItWithTheServerTime() {
        givenAttemptEndingAt(NOW.plusSeconds(600), "IN_PROGRESS");
        var response = JSON.createObjectNode().set("selected", JSON.createArrayNode().add("A"));
        var request = new AnswerRequest(response, "ANSWERED", 12);

        service.saveAnswer(7, 50, 9, request);

        verify(repository).saveResponse(50, 9, response, "ANSWERED", 12, NOW);
    }

    @Test
    void savingWithinThirtySecondsAfterTheEndIsStillAccepted() {
        givenAttemptEndingAt(NOW.minusSeconds(30), "IN_PROGRESS");

        service.saveAnswer(7, 50, 9, new AnswerRequest(null, "NOT_ANSWERED", 3));

        verify(repository).saveResponse(50, 9, null, "NOT_ANSWERED", 3, NOW);
    }

    @Test
    void savingMoreThanThirtySecondsAfterTheEndIsRefused() {
        givenAttemptEndingAt(NOW.minusSeconds(31), "IN_PROGRESS");

        AttemptClosedException exception = assertThrows(AttemptClosedException.class,
                () -> service.saveAnswer(7, 50, 9, new AnswerRequest(null, "NOT_ANSWERED", 3)));

        assertEquals("Time is up. Your test has been submitted.", exception.getMessage());
        verify(repository, never()).saveResponse(anyLong(), anyLong(), any(), any(), org.mockito.ArgumentMatchers.anyInt(),
                any());
    }

    @Test
    void savingAfterSubmitIsRefused() {
        givenAttemptEndingAt(NOW.plusSeconds(600), "SUBMITTED");

        assertThrows(AttemptClosedException.class,
                () -> service.saveAnswer(7, 50, 9, new AnswerRequest(null, "NOT_ANSWERED", 3)));
    }

    @Test
    void savingAnInvalidAnswerIsRejectedAndNothingIsStored() {
        givenAttemptEndingAt(NOW.plusSeconds(600), "IN_PROGRESS");
        var response = JSON.createObjectNode().set("selected", JSON.createArrayNode().add("E"));

        assertThrows(InvalidAnswerException.class,
                () -> service.saveAnswer(7, 50, 9, new AnswerRequest(response, "ANSWERED", 3)));
        verify(repository, never()).saveResponse(anyLong(), anyLong(), any(), any(), org.mockito.ArgumentMatchers.anyInt(),
                any());
    }

    @Test
    void savingForAQuestionOutsideTheTestIsNotFound() {
        givenAttemptEndingAt(NOW.plusSeconds(600), "IN_PROGRESS");
        when(repository.findQuestionInTest(1, 99)).thenReturn(Optional.empty());

        assertThrows(AttemptNotFoundException.class,
                () -> service.saveAnswer(7, 50, 99, new AnswerRequest(null, "NOT_ANSWERED", 3)));
    }

    private void givenAttemptEndingAt(Instant endsAt, String status) {
        when(repository.findOwnedForUpdate(50, 7)).thenReturn(Optional.of(new AttemptRepository.AttemptRow(50, 7, 1,
                "Paper", status, endsAt.minusSeconds(3600), endsAt)));
        var options = JSON.createArrayNode();
        for (String key : List.of("A", "B", "C", "D")) {
            options.add(JSON.createObjectNode().put("key", key).put("text", "x"));
        }
        when(repository.findQuestionInTest(1, 9))
                .thenReturn(Optional.of(new AttemptRepository.QuestionShape("single", options)));
    }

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

    @Test
    void submittingClosesTheAttemptAndCountsUnsavedQuestionsAsNotVisited() {
        givenAttemptEndingAt(NOW.plusSeconds(600), "IN_PROGRESS");
        when(repository.countQuestions(1)).thenReturn(5);
        when(repository.countSavedByState(50)).thenReturn(Map.of("ANSWERED", 2, "MARKED", 1));

        SubmitResponse result = service.submit(7, 50);

        verify(repository).markSubmitted(50, "SUBMITTED", NOW);
        verify(scoringService).scoreAttempt(50);
        assertEquals("SUBMITTED", result.status());
        assertEquals(5, result.totalQuestions());
        assertEquals(2, result.counts().get("ANSWERED"));
        assertEquals(1, result.counts().get("MARKED"));
        assertEquals(2, result.counts().get("NOT_VISITED"));
    }

    @Test
    void submittingAtOrAfterTheEndTimeClosesTheAttemptAsAutoSubmitted() {
        givenAttemptEndingAt(NOW, "IN_PROGRESS");
        when(repository.countQuestions(1)).thenReturn(1);
        when(repository.countSavedByState(50)).thenReturn(Map.of("ANSWERED", 1));

        SubmitResponse result = service.submit(7, 50);

        verify(repository).markSubmitted(50, "AUTO_SUBMITTED", NOW);
        verify(scoringService).scoreAttempt(50);
        assertEquals("AUTO_SUBMITTED", result.status());
    }

    @Test
    void submittingAnAlreadySubmittedAttemptChangesNothingAndReturnsTheFirstResult() {
        givenAttemptEndingAt(NOW.plusSeconds(600), "SUBMITTED");
        Instant firstSubmittedAt = NOW.minusSeconds(100);
        when(repository.findSubmittedAt(50)).thenReturn(firstSubmittedAt);
        when(repository.countQuestions(1)).thenReturn(1);
        when(repository.countSavedByState(50)).thenReturn(Map.of("ANSWERED", 1));

        SubmitResponse result = service.submit(7, 50);

        assertEquals("SUBMITTED", result.status());
        assertEquals(firstSubmittedAt, result.submittedAt());
        verify(repository, never()).markSubmitted(anyLong(), any(), any());
        verify(scoringService, never()).scoreAttempt(anyLong());
    }

    @Test
    void submitStoresTheTimeAtTheDatabasePrecisionSoARepeatSubmitReturnsTheSameTime() {
        Instant withNanos = NOW.plusNanos(123_456_789);
        AttemptService nanoService = new AttemptService(repository, consentService, new AnswerValidator(),
                scoringService, Clock.fixed(withNanos, ZoneOffset.UTC));
        givenAttemptEndingAt(NOW.plusSeconds(600), "IN_PROGRESS");
        when(repository.countSavedByState(50)).thenReturn(Map.of());

        SubmitResponse result = nanoService.submit(7, 50);

        Instant stored = NOW.plusNanos(123_456_000);
        verify(repository).markSubmitted(50, "SUBMITTED", stored);
        assertEquals(stored, result.submittedAt());
    }

    @Test
    void submittingAnotherStudentsAttemptIsNotFound() {
        when(repository.findOwnedForUpdate(50, 8)).thenReturn(Optional.empty());

        assertThrows(AttemptNotFoundException.class, () -> service.submit(8, 50));
    }

    @Test
    void autoSubmitClosesAnAttemptPastItsEnd() {
        when(repository.findForUpdate(50)).thenReturn(Optional.of(new AttemptRepository.AttemptRow(50, 7, 1, "Paper",
                "IN_PROGRESS", NOW.minusSeconds(3600), NOW.minusSeconds(1))));
        when(repository.countSavedByState(50)).thenReturn(Map.of());

        assertTrue(service.autoSubmit(50));

        verify(repository).markSubmitted(50, "AUTO_SUBMITTED", NOW);
        verify(scoringService).scoreAttempt(50);
    }

    @Test
    void autoSubmitLeavesARunningOrClosedAttemptAlone() {
        when(repository.findForUpdate(50)).thenReturn(Optional.of(new AttemptRepository.AttemptRow(50, 7, 1, "Paper",
                "IN_PROGRESS", NOW.minusSeconds(60), NOW.plusSeconds(60))));
        when(repository.findForUpdate(51)).thenReturn(Optional.of(new AttemptRepository.AttemptRow(51, 7, 1, "Paper",
                "SUBMITTED", NOW.minusSeconds(3600), NOW.minusSeconds(1))));

        assertFalse(service.autoSubmit(50));
        assertFalse(service.autoSubmit(51));

        verify(repository, never()).markSubmitted(anyLong(), any(), any());
    }

    private static long anyLong() {
        return org.mockito.ArgumentMatchers.anyLong();
    }

    private static AttemptRepository.AttemptRow row(long id) {
        return new AttemptRepository.AttemptRow(id, 7, 1, "Paper", "IN_PROGRESS", NOW, NOW.plusSeconds(180 * 60));
    }
}
