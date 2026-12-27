package in.jeeplatform.backend.paper;

import java.util.List;

/**
 * Outcome of building full papers. "problems" holds one sentence per paper that was not built, for example
 * "2024 Paper 1 is missing 1 approved question".
 */
public record PaperBuildSummary(int built, int unchanged, List<String> problems) {

    public static PaperBuildSummary none() {
        return new PaperBuildSummary(0, 0, List.of());
    }
}
