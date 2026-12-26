package in.jeeplatform.backend.leaderboard;

import java.util.List;

public class LeaderboardVisibility {

    /**
     * Ranks are already assigned before this runs, so hiding a student leaves a gap
     * instead of moving everyone else up and revealing who was hidden.
     */
    public List<LeaderboardRow> visibleTo(long viewerId, List<RankedStudent> ranked) {
        return ranked.stream()
                .filter(student -> !student.hiddenFromLeaderboard() || student.studentId() == viewerId)
                .map(student -> new LeaderboardRow(student.rank(), student.displayName(),
                        student.score(), student.studentId() == viewerId))
                .toList();
    }
}
