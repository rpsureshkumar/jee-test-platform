package in.jeeplatform.backend.leaderboard;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class LeaderboardVisibilityTest {

    private static final long HIDDEN_ID = 2L;
    private final LeaderboardVisibility visibility = new LeaderboardVisibility();
    private final List<RankedStudent> ranked = List.of(
            new RankedStudent(1L, "Asha", false, 90, 1),
            new RankedStudent(HIDDEN_ID, "Hidden Student", true, 80, 2),
            new RankedStudent(3L, "Ravi", false, 70, 3));

    @Test
    void hiddenStudentNameIsNotShownToOtherStudents() {
        List<LeaderboardRow> rows = visibility.visibleTo(1L, ranked);

        assertThat(rows).extracting(LeaderboardRow::displayName)
                .containsExactly("Asha", "Ravi")
                .doesNotContain("Hidden Student");
    }

    @Test
    void ranksStayTheSameWhenAStudentIsHidden() {
        assertThat(visibility.visibleTo(1L, ranked)).extracting(LeaderboardRow::rank)
                .containsExactly(1, 3);
    }

    @Test
    void hiddenStudentSeesOwnRankMarkedAsSelf() {
        List<LeaderboardRow> rows = visibility.visibleTo(HIDDEN_ID, ranked);

        assertThat(rows).filteredOn(LeaderboardRow::self).singleElement()
                .satisfies(row -> {
                    assertThat(row.displayName()).isEqualTo("Hidden Student");
                    assertThat(row.rank()).isEqualTo(2);
                });
    }
}
