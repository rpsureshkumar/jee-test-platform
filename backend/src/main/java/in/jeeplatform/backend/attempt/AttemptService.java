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

    static final String TIME_IS_UP_MESSAGE = "Time is up. Your test has been submitted.";
    private static final Duration SAVE_GRACE = Duration.ofSeconds(30);

    private final AttemptRepository repository;
    private final ConsentService consentService;
    private final AnswerValidator answerValidator;
    private final Clock clock;

    AttemptService(AttemptRepository repository, ConsentService consentService, AnswerValidator answerValidator,
            Clock clock) {
        this.repository = repository;
        this.consentService = consentService;
        this.answerValidator = answerValidator;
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

    /** Saving is idempotent: the same request twice leaves the same stored answer. */
    @Transactional
    public SavedResponse saveAnswer(long studentId, long attemptId, long questionId, AnswerRequest request) {
        AttemptRepository.AttemptRow attempt = repository.findOwnedForUpdate(attemptId, studentId)
                .orElseThrow(() -> new AttemptNotFoundException("Attempt not found"));
        Instant now = clock.instant();
        // The grace covers a save that was sent just before the end but arrived late on a slow connection.
        boolean timeIsUp = now.isAfter(attempt.endsAt().plus(SAVE_GRACE));
        if (!attempt.status().equals("IN_PROGRESS") || timeIsUp) {
            throw new AttemptClosedException(TIME_IS_UP_MESSAGE);
        }
        AttemptRepository.QuestionShape question = repository.findQuestionInTest(attempt.testId(), questionId)
                .orElseThrow(() -> new AttemptNotFoundException("Question not found in this test"));
        answerValidator.validate(question.type(), question.options(), request.state(), request.response());
        return repository.saveResponse(attemptId, questionId, request.response(), request.state(),
                request.timeSpentSeconds(), now);
    }

    private AttemptResponse load(AttemptRepository.AttemptRow attempt) {
        Instant now = clock.instant();
        long secondsRemaining = Math.max(0, Duration.between(now, attempt.endsAt()).toSeconds());
        return new AttemptResponse(attempt.id(), attempt.testId(), attempt.testTitle(), attempt.status(),
                attempt.startedAt(), attempt.endsAt(), now, secondsRemaining,
                repository.findQuestions(attempt.testId()), repository.findResponses(attempt.id()));
    }
}
