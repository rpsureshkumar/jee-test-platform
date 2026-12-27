package in.jeeplatform.backend.attempt;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import in.jeeplatform.backend.consent.ConsentException;
import in.jeeplatform.backend.consent.ConsentService;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AttemptService {

    static final String CONSENT_NEEDED_MESSAGE = "Your parent's consent is needed before your first test";

    /** The outcome of a start request; created tells the controller whether to answer 201 or 200. */
    public record StartResult(AttemptResponse attempt, boolean created) {
    }

    private final AttemptRepository repository;
    private final ConsentService consentService;
    private final Clock clock;

    AttemptService(AttemptRepository repository, ConsentService consentService, Clock clock) {
        this.repository = repository;
        this.consentService = consentService;
        this.clock = clock;
    }

    @Transactional
    public StartResult startOrResume(long studentId, long testId) {
        if (!consentService.hasActiveConsent(studentId)) {
            throw new ConsentException(HttpStatus.FORBIDDEN, "CONSENT_REQUIRED", CONSENT_NEEDED_MESSAGE);
        }
        AttemptRepository.TestRow test = repository.findTest(testId)
                .orElseThrow(() -> new AttemptNotFoundException("Test not found"));

        repository.lockStudent(studentId);
        var existing = repository.findInProgress(studentId, testId);
        if (existing.isPresent()) {
            return new StartResult(load(existing.get()), false);
        }
        // The server clock decides both times; nothing from the browser is used.
        Instant startedAt = clock.instant();
        Instant endsAt = startedAt.plus(Duration.ofMinutes(test.durationMinutes()));
        long attemptId = repository.insert(studentId, testId, startedAt, endsAt);
        return new StartResult(load(repository.findOwned(attemptId, studentId).orElseThrow()), true);
    }

    @Transactional(readOnly = true)
    public AttemptResponse getAttempt(long studentId, long attemptId) {
        return load(repository.findOwned(attemptId, studentId)
                .orElseThrow(() -> new AttemptNotFoundException("Attempt not found")));
    }

    private AttemptResponse load(AttemptRepository.AttemptRow attempt) {
        Instant now = clock.instant();
        long secondsRemaining = Math.max(0, Duration.between(now, attempt.endsAt()).toSeconds());
        return new AttemptResponse(attempt.id(), attempt.testId(), attempt.testTitle(), attempt.status(),
                attempt.startedAt(), attempt.endsAt(), now, secondsRemaining,
                repository.findQuestions(attempt.testId()), repository.findResponses(attempt.id()));
    }
}
