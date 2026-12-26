package in.jeeplatform.backend.leaderboard;

/** Internal ranking entry; never serialised to clients. */
public record RankedStudent(long studentId, String displayName, boolean hiddenFromLeaderboard,
                            double score, int rank) {
}
