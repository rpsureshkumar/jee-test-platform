package in.jeeplatform.backend.leaderboard;

/**
 * The only shape a leaderboard endpoint may return. It deliberately has no email,
 * parent or student-id fields so private data cannot leak through a ranking.
 */
public record LeaderboardRow(int rank, String displayName, double score, boolean self) {

    /**
     * Display names are typed in by the admin, so one that looks like an email address
     * is replaced rather than shown to other students.
     */
    public LeaderboardRow {
        if (displayName == null || displayName.contains("@")) {
            displayName = "Student " + rank;
        }
    }
}
