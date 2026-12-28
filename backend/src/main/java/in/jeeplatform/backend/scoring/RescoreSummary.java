package in.jeeplatform.backend.scoring;

/** Result of re-scoring after a key change. "message" is the sentence shown to the admin when any attempt failed. */
public record RescoreSummary(int rescored, int failed, String message) {

    public static RescoreSummary none() {
        return new RescoreSummary(0, 0, null);
    }
}
