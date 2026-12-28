package in.jeeplatform.backend.attempt;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Submits attempts whose time is up, so a student who closed the browser still gets a score. */
@Component
class AttemptAutoSubmitJob {

    private static final Logger LOGGER = LoggerFactory.getLogger(AttemptAutoSubmitJob.class);

    private final AttemptService attemptService;

    AttemptAutoSubmitJob(AttemptService attemptService) {
        this.attemptService = attemptService;
    }

    @Scheduled(
            initialDelayString = "${app.attempts.auto-submit-initial-delay:PT0S}",
            fixedDelayString = "${app.attempts.auto-submit-interval:PT30S}")
    void run() {
        runOnce();
    }

    int runOnce() {
        List<Long> dueIds = attemptService.findAttemptIdsPastEnd();
        int submitted = 0;
        for (long attemptId : dueIds) {
            // One attempt failing must not stop the others from being submitted.
            try {
                if (attemptService.autoSubmit(attemptId)) {
                    submitted++;
                }
            } catch (RuntimeException exception) {
                LOGGER.error("Auto-submit failed for attempt {}", attemptId, exception);
            }
        }
        return submitted;
    }
}
