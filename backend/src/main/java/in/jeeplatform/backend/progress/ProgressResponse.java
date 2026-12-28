package in.jeeplatform.backend.progress;

import java.util.List;

/**
 * scorePoints are in submission order. weakChapters come from the latest attempts only; attemptsConsidered
 * says how many attempts they are based on.
 */
public record ProgressResponse(long studentId, List<ScorePoint> scorePoints, List<WeakChapter> weakChapters,
        int attemptsConsidered) {
}
