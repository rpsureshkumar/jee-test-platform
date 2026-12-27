package in.jeeplatform.backend.paper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;

/** Picks questions for a chapter test: 30% easy, 50% medium, 20% hard where the pool allows. */
class QuestionMixSelector {

    private static final double EASY_SHARE = 0.3;
    private static final double HARD_SHARE = 0.2;

    private final RandomGenerator random;

    QuestionMixSelector(RandomGenerator random) {
        this.random = random;
    }

    /**
     * Uses the unseen questions alone when they are enough for the whole test; otherwise the full pool, so a
     * student who has seen most of a small chapter still gets a test. The caller guarantees all.size() >= count.
     */
    List<QuestionCandidate> select(List<QuestionCandidate> unseen, List<QuestionCandidate> all, int count) {
        List<QuestionCandidate> pool = unseen.size() >= count ? unseen : all;
        Map<String, List<QuestionCandidate>> byDifficulty = pool.stream()
                .collect(Collectors.groupingBy(QuestionCandidate::difficulty));
        int easyTarget = (int) Math.round(count * EASY_SHARE);
        int hardTarget = (int) Math.round(count * HARD_SHARE);
        Map<String, Integer> targets = Map.of("easy", easyTarget, "hard", hardTarget,
                "medium", count - easyTarget - hardTarget);

        List<QuestionCandidate> chosen = new ArrayList<>();
        List<QuestionCandidate> leftover = new ArrayList<>();
        for (Map.Entry<String, Integer> target : targets.entrySet()) {
            List<QuestionCandidate> bucket = new ArrayList<>(byDifficulty.getOrDefault(target.getKey(), List.of()));
            Collections.shuffle(bucket, random);
            int taken = Math.min(target.getValue(), bucket.size());
            chosen.addAll(bucket.subList(0, taken));
            leftover.addAll(bucket.subList(taken, bucket.size()));
        }
        Collections.shuffle(leftover, random);
        chosen.addAll(leftover.subList(0, count - chosen.size()));
        Collections.shuffle(chosen, random);
        return chosen;
    }
}
