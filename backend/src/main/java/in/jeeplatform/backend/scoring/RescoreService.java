package in.jeeplatform.backend.scoring;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Re-scores submitted attempts after an answer key change; one failing attempt never stops the others. */
@Service
public class RescoreService {

    private static final Logger LOG = LoggerFactory.getLogger(RescoreService.class);

    private final ScoringService scoringService;

    RescoreService(ScoringService scoringService) {
        this.scoringService = scoringService;
    }

    /** Takes question id to reason. Not transactional itself: each attempt commits or rolls back on its own. */
    public RescoreSummary rescore(Map<String, String> reasonByQuestionId) {
        int rescored = 0;
        int failed = 0;
        for (Map.Entry<String, String> change : reasonByQuestionId.entrySet()) {
            for (long attemptId : scoringService.findSubmittedAttemptIds(change.getKey())) {
                try {
                    scoringService.rescoreAttempt(attemptId, change.getKey(), change.getValue());
                    rescored++;
                } catch (RuntimeException failure) {
                    LOG.warn("Attempt {} could not be re-scored for question {}", attemptId, change.getKey(), failure);
                    failed++;
                }
            }
        }
        return new RescoreSummary(rescored, failed, failed == 0 ? null : message(failed));
    }

    private String message(int failed) {
        return failed == 1 ? "1 attempt could not be re-scored" : failed + " attempts could not be re-scored";
    }
}
