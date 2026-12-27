package in.jeeplatform.backend.paper;

import java.util.Set;

/** Where chapter tests learn which questions a student has just seen, so they can be left out. */
public interface RecentAttemptQuestions {

    /** Question ids (not row ids) used in the student's most recent attempts. */
    Set<String> questionIdsInLastAttempts(long studentId, int attemptCount);
}
