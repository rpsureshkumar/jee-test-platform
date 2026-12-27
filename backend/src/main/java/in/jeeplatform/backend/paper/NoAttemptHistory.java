package in.jeeplatform.backend.paper;

import java.util.Set;

import org.springframework.stereotype.Component;

/** Stand-in until attempts are stored: no question counts as recently seen. */
@Component
class NoAttemptHistory implements RecentAttemptQuestions {

    @Override
    public Set<String> questionIdsInLastAttempts(long studentId, int attemptCount) {
        return Set.of();
    }
}
