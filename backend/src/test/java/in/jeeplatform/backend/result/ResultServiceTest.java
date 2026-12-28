package in.jeeplatform.backend.result;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class ResultServiceTest {

    private static final Instant NOW = Instant.parse("2031-01-10T07:00:00Z");

    private final ResultRepository repository = mock(ResultRepository.class);
    private final ResultService service = new ResultService(repository, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void anAttemptOfAnotherStudentIsReportedAsResultNotFound() {
        when(repository.findOwnedHeader(5, 8)).thenReturn(Optional.empty());

        ResultNotFoundException exception = assertThrows(ResultNotFoundException.class,
                () -> service.getResult(8, 5));

        assertEquals("Result not found", exception.getMessage());
        verify(repository, never()).findQuestionResults(5);
    }

    @Test
    void anAttemptStillInProgressHasNoResultYet() {
        when(repository.findOwnedHeader(5, 8)).thenReturn(Optional.of(header("IN_PROGRESS", null)));

        assertThrows(ResultNotReadyException.class, () -> service.getResult(8, 5));
    }

    @Test
    void aLiveTestResultIsHeldUntilTheWindowEnds() {
        when(repository.findOwnedHeader(5, 8))
                .thenReturn(Optional.of(header("SUBMITTED", NOW.plusSeconds(60))));

        ResultNotReadyException exception = assertThrows(ResultNotReadyException.class,
                () -> service.getResult(8, 5));

        assertEquals("The result will be shown when the live test ends", exception.getMessage());
        verify(repository, never()).findQuestionResults(5);
    }

    @Test
    void aLiveTestResultIsShownOnceTheWindowHasEnded() {
        when(repository.findOwnedHeader(5, 8)).thenReturn(Optional.of(header("SUBMITTED", NOW)));
        when(repository.findQuestionResults(5)).thenReturn(List.of());
        when(repository.sumMarks(5)).thenReturn(BigDecimal.ZERO);

        assertEquals(5, service.getResult(8, 5).attemptId());
    }

    @Test
    void totalsGroupBySubjectAndSectionAndAccuracyCountsAttemptedQuestionsOnly() {
        when(repository.findOwnedHeader(5, 8)).thenReturn(Optional.of(header("SUBMITTED", null)));
        when(repository.findQuestionResults(5)).thenReturn(List.of(
                question(1, 10, "Physics", "CORRECT", "4", 30),
                question(2, 10, "Physics", "WRONG", "-1", 60),
                question(3, 11, "Chemistry", "UNATTEMPTED", "0", 0),
                question(4, 11, "Chemistry", "CORRECT", "4", 90)));
        when(repository.sumMarks(5)).thenReturn(new BigDecimal("7"));

        ResultResponse result = service.getResult(8, 5);

        assertEquals(new BigDecimal("7"), result.marks());
        assertEquals(2, result.total().correct());
        assertEquals(1, result.total().wrong());
        assertEquals(1, result.total().unattempted());
        assertEquals(new BigDecimal("66.7"), result.total().accuracy());
        assertEquals(new BigDecimal("45.0"), result.total().secondsPerQuestion());
        assertEquals(List.of("Physics", "Chemistry"),
                result.subjects().stream().map(ResultResponse.SubjectResult::subject).toList());
        ResultResponse.SubjectResult physics = result.subjects().get(0);
        assertEquals(new BigDecimal("3"), physics.marks());
        assertEquals(new BigDecimal("50.0"), physics.breakdown().accuracy());
        assertEquals(1, physics.sections().size());
        assertEquals(new BigDecimal("4"), result.subjects().get(1).sections().get(0).marks());
        assertEquals(1, result.subjects().get(1).sections().get(0).breakdown().unattempted());
    }

    @Test
    void aSectionWithNothingAttemptedHasZeroAccuracy() {
        when(repository.findOwnedHeader(5, 8)).thenReturn(Optional.of(header("SUBMITTED", null)));
        when(repository.findQuestionResults(5))
                .thenReturn(List.of(question(1, 10, "Physics", "UNATTEMPTED", "0", 0)));
        when(repository.sumMarks(5)).thenReturn(BigDecimal.ZERO);

        assertEquals(BigDecimal.ZERO, service.getResult(8, 5).total().accuracy());
    }

    private static ResultRepository.AttemptHeader header(String status, Instant liveTestEndsAt) {
        return new ResultRepository.AttemptHeader(5, "Mock", status, NOW.minusSeconds(600), liveTestEndsAt,
                liveTestEndsAt == null ? null : 9L);
    }

    private static ResultResponse.QuestionResult question(long id, long sectionId, String subject, String outcome,
            String marks, int seconds) {
        return new ResultResponse.QuestionResult(id, "q-" + id, sectionId, "Section " + sectionId, (int) id,
                subject, "single", "Stem", null, null, null, outcome, new BigDecimal(marks), seconds, "Solution");
    }
}
