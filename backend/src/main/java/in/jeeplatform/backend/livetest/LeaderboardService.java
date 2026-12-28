package in.jeeplatform.backend.livetest;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LeaderboardService {

    private static final Comparator<LeaderboardEntryRecord> RANK_ORDER = Comparator
            .comparing(LeaderboardEntryRecord::totalMarks).reversed()
            .thenComparingInt(LeaderboardEntryRecord::wrongAnswers)
            .thenComparing(LeaderboardEntryRecord::displayName, String.CASE_INSENSITIVE_ORDER);

    private final LiveTestRepository liveTestRepository;
    private final LeaderboardRepository leaderboardRepository;
    private final Clock clock;

    LeaderboardService(LiveTestRepository liveTestRepository, LeaderboardRepository leaderboardRepository,
            Clock clock) {
        this.liveTestRepository = liveTestRepository;
        this.leaderboardRepository = leaderboardRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public LiveTestLeaderboardResponse read(long liveTestId, long viewerId) {
        LiveTestRecord liveTest = liveTestRepository.findById(liveTestId).orElseThrow(
                () -> new LiveTestException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Live test not found"));
        if (clock.instant().isBefore(liveTest.endsAt())) {
            throw new LiveTestException(HttpStatus.CONFLICT, "LEADERBOARD_NOT_OPEN",
                    "Ranks open when the test ends");
        }
        List<LeaderboardEntryRecord> sorted = new ArrayList<>(
                leaderboardRepository.findSubmittedEntries(liveTestId));
        sorted.sort(RANK_ORDER);

        // Ranks are assigned over everyone, then hidden students are dropped, so hiding leaves a gap
        // instead of moving others up. Equal totals share the rank of the first of them (1, 2, 2, 4);
        // fewer wrong answers only decides the order within the tie.
        List<LiveTestLeaderboardResponse.Entry> entries = new ArrayList<>();
        int rank = 0;
        for (int index = 0; index < sorted.size(); index++) {
            LeaderboardEntryRecord entry = sorted.get(index);
            if (index == 0 || entry.totalMarks().compareTo(sorted.get(index - 1).totalMarks()) != 0) {
                rank = index + 1;
            }
            boolean self = entry.studentId() == viewerId;
            if (!entry.hidden() || self) {
                entries.add(new LiveTestLeaderboardResponse.Entry(rank, shownName(entry.displayName(), rank),
                        entry.totalMarks(), entry.wrongAnswers(), entry.subjectMarks(), self));
            }
        }
        return new LiveTestLeaderboardResponse(liveTest.id(), liveTest.title(), sorted.size(), entries);
    }

    // Names are typed in by the admin; one that looks like an email address is not shown to others.
    private static String shownName(String displayName, int rank) {
        return displayName == null || displayName.contains("@") ? "Student " + rank : displayName;
    }
}
