package in.jeeplatform.backend.livetest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class LiveTestServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-27T00:00:00Z");

    private final LiveTestRepository repository = mock(LiveTestRepository.class);
    private final LiveTestService service = new LiveTestService(repository, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void windowShorterThanTheTestIsRefusedAndNothingIsSaved() {
        when(repository.findTestDuration(7)).thenReturn(Optional.of(180));
        OffsetDateTime start = at("2026-12-28T03:30:00Z");

        assertThatThrownBy(() -> service.schedule(1, new LiveTestRequest(7L, "Mock", start, start.plusHours(1))))
                .hasMessage("The window is shorter than the test duration")
                .extracting(error -> ((LiveTestException) error).status()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(repository, never()).insert(anyLong(), any(), any(), any(), anyLong());
    }

    @Test
    void windowExactlyAsLongAsTheTestIsAccepted() {
        when(repository.findTestDuration(7)).thenReturn(Optional.of(180));
        when(repository.insert(anyLong(), any(), any(), any(), anyLong())).thenReturn(5L);
        OffsetDateTime start = at("2026-12-28T03:30:00Z");
        when(repository.findById(5)).thenReturn(Optional.of(new LiveTestRecord(5, 7, "FULL_PAPER", 180, "Mock",
                start.toInstant(), start.plusHours(3).toInstant(), 2)));

        LiveTestResponse response = service.schedule(1, new LiveTestRequest(7L, " Mock ", start, start.plusHours(3)));

        assertThat(response.status()).isEqualTo("SCHEDULED");
        assertThat(response.startTime().getOffset()).isEqualTo(ZoneOffset.ofHoursMinutes(5, 30));
        assertThat(response.invitedStudentCount()).isEqualTo(2);
        verify(repository).insert(7, "Mock", start.toInstant(), start.plusHours(3).toInstant(), 1);
    }

    @Test
    void upcomingListsOpenWindowsWithTheServerTimeAndStatus() {
        Instant started = NOW.minusSeconds(600);
        Instant later = NOW.plusSeconds(3600);
        when(repository.findAttemptIdsByLiveTest(5)).thenReturn(java.util.Map.of(1L, 99L));
        when(repository.findEndingAfter(NOW.minus(java.time.Duration.ofDays(7)))).thenReturn(java.util.List.of(
                new LiveTestRecord(1, 7, "FULL_PAPER", 180, "Running", started, NOW.plusSeconds(9000), 2),
                new LiveTestRecord(2, 7, "FULL_PAPER", 180, "Coming", later, later.plusSeconds(10800), 2)));

        UpcomingLiveTestsResponse response = service.findUpcoming(5);

        assertThat(response.serverNow().toInstant()).isEqualTo(NOW);
        assertThat(response.liveTests().get(0).joined()).isTrue();
        assertThat(response.liveTests().get(0).attemptId()).isEqualTo(99L);
        assertThat(response.liveTests().get(1).joined()).isFalse();
        assertThat(response.liveTests().get(1).attemptId()).isNull();
        assertThat(response.liveTests()).extracting(UpcomingLiveTestsResponse.Entry::status)
                .containsExactly("LIVE", "SCHEDULED");
        assertThat(response.liveTests().get(1).startTime().getOffset())
                .isEqualTo(ZoneOffset.ofHoursMinutes(5, 30));
    }

    @Test
    void upcomingTellsAttendedFromMissedForEndedTests() {
        Instant started = NOW.minus(java.time.Duration.ofDays(2)).minusSeconds(10800);
        Instant ended = NOW.minus(java.time.Duration.ofDays(2));
        when(repository.findAttemptIdsByLiveTest(5)).thenReturn(java.util.Map.of(1L, 41L));
        when(repository.findEndingAfter(NOW.minus(java.time.Duration.ofDays(7)))).thenReturn(java.util.List.of(
                new LiveTestRecord(1, 7, "FULL_PAPER", 180, "Attended", started, ended, 2),
                new LiveTestRecord(2, 7, "FULL_PAPER", 180, "Missed", started, ended, 2)));

        UpcomingLiveTestsResponse response = service.findUpcoming(5);

        assertThat(response.liveTests()).extracting(UpcomingLiveTestsResponse.Entry::status)
                .containsExactly("ENDED", "ENDED");
        assertThat(response.liveTests()).extracting(UpcomingLiveTestsResponse.Entry::joined)
                .containsExactly(true, false);
        assertThat(response.liveTests()).extracting(UpcomingLiveTestsResponse.Entry::attemptId)
                .containsExactly(41L, null);
    }

    @Test
    void startInThePastIsRefused() {
        when(repository.findTestDuration(7)).thenReturn(Optional.of(180));
        OffsetDateTime start = at("2026-12-26T03:30:00Z");

        assertThatThrownBy(() -> service.schedule(1, new LiveTestRequest(7L, "Mock", start, start.plusHours(4))))
                .hasMessage("The start time must be in the future");
    }

    @Test
    void endBeforeStartIsRefused() {
        when(repository.findTestDuration(7)).thenReturn(Optional.of(30));
        OffsetDateTime start = at("2026-12-28T03:30:00Z");

        assertThatThrownBy(() -> service.schedule(1, new LiveTestRequest(7L, "Mock", start, start.minusHours(1))))
                .hasMessage("The end time must be after the start time");
    }

    @Test
    void startedTestCannotBeUpdatedOrDeleted() {
        when(repository.findById(5)).thenReturn(Optional.of(new LiveTestRecord(5, 7, "FULL_PAPER", 180, "Mock",
                NOW.minusSeconds(60), NOW.plusSeconds(3 * 3600), 0)));
        OffsetDateTime start = at("2026-12-28T03:30:00Z");

        assertThatThrownBy(() -> service.update(5, new LiveTestRequest(7L, "Mock", start, start.plusHours(4))))
                .extracting(error -> ((LiveTestException) error).status()).isEqualTo(HttpStatus.CONFLICT);
        assertThatThrownBy(() -> service.delete(5))
                .extracting(error -> ((LiveTestException) error).status()).isEqualTo(HttpStatus.CONFLICT);
        verify(repository, never()).delete(anyLong());
    }

    @Test
    void unknownLiveTestIsNotFound() {
        when(repository.findById(9)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(9))
                .extracting(error -> ((LiveTestException) error).status()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void statusFollowsTheClock() {
        when(repository.findById(5)).thenReturn(Optional.of(new LiveTestRecord(5, 7, "FULL_PAPER", 180, "Mock",
                NOW.minusSeconds(3600), NOW.plusSeconds(3600), 0)));

        assertThat(service.get(5).status()).isEqualTo("LIVE");
    }

    private static OffsetDateTime at(String instant) {
        return OffsetDateTime.ofInstant(Instant.parse(instant), ZoneOffset.UTC);
    }
}
