package in.jeeplatform.backend.livetest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class LeaderboardServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-28T12:00:00Z");

    private final LiveTestRepository liveTests = mock(LiveTestRepository.class);
    private final LeaderboardRepository leaderboard = mock(LeaderboardRepository.class);
    private final LeaderboardService service = new LeaderboardService(liveTests, leaderboard,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void scoresOf200And180And180And150GetRanks1And2And2And4() {
        givenLiveTestEndedAt(NOW.minusSeconds(60));
        when(leaderboard.findSubmittedEntries(1)).thenReturn(List.of(
                entry(1, "Asha", 200, 3, false), entry(2, "Bala", 180, 5, false),
                entry(3, "Chitra", 180, 2, false), entry(4, "Dev", 150, 1, false)));

        LiveTestLeaderboardResponse response = service.read(1, 1);

        assertThat(response.entries()).extracting(LiveTestLeaderboardResponse.Entry::rank)
                .containsExactly(1, 2, 2, 4);
        assertThat(response.participantCount()).isEqualTo(4);
    }

    @Test
    void studentsTiedOnTotalAreOrderedByFewerWrongAnswers() {
        givenLiveTestEndedAt(NOW.minusSeconds(60));
        when(leaderboard.findSubmittedEntries(1)).thenReturn(List.of(
                entry(2, "Bala", 180, 5, false), entry(3, "Chitra", 180, 2, false)));

        LiveTestLeaderboardResponse response = service.read(1, 9);

        assertThat(response.entries()).extracting(LiveTestLeaderboardResponse.Entry::displayName)
                .containsExactly("Chitra", "Bala");
    }

    @Test
    void hiddenStudentIsLeftOutForOthersLeavingAGapButShownToThemselves() {
        givenLiveTestEndedAt(NOW.minusSeconds(60));
        when(leaderboard.findSubmittedEntries(1)).thenReturn(List.of(
                entry(1, "Asha", 200, 0, true), entry(2, "Bala", 180, 0, false)));

        assertThat(service.read(1, 2).entries()).extracting(LiveTestLeaderboardResponse.Entry::displayName)
                .containsExactly("Bala");
        assertThat(service.read(1, 2).entries().get(0).rank()).isEqualTo(2);
        assertThat(service.read(1, 1).entries()).hasSize(2);
        assertThat(service.read(1, 1).entries().get(0).self()).isTrue();
    }

    @Test
    void displayNameThatLooksLikeAnEmailIsReplaced() {
        givenLiveTestEndedAt(NOW.minusSeconds(60));
        when(leaderboard.findSubmittedEntries(1)).thenReturn(List.of(entry(1, "asha@example.com", 200, 0, false)));

        assertThat(service.read(1, 9).entries().get(0).displayName()).isEqualTo("Student 1");
    }

    @Test
    void beforeTheEndTimeTheLeaderboardIsRefusedWith409() {
        givenLiveTestEndedAt(NOW.plusSeconds(60));

        assertThatThrownBy(() -> service.read(1, 1)).hasMessage("Ranks open when the test ends")
                .extracting(error -> ((LiveTestException) error).status()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void unknownLiveTestIsNotFound() {
        when(liveTests.findById(1)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.read(1, 1))
                .extracting(error -> ((LiveTestException) error).status()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private void givenLiveTestEndedAt(Instant endsAt) {
        when(liveTests.findById(1)).thenReturn(Optional.of(new LiveTestRecord(1, 7, "FULL_PAPER", 180, "Mock",
                endsAt.minusSeconds(10800), endsAt, 4)));
    }

    private static LeaderboardEntryRecord entry(long studentId, String name, int total, int wrong, boolean hidden) {
        return new LeaderboardEntryRecord(studentId, name, hidden, BigDecimal.valueOf(total), wrong,
                Map.of("Physics", BigDecimal.valueOf(total)));
    }
}
