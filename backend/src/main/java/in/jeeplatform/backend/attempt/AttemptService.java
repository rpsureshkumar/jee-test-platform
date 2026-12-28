package in.jeeplatform.backend.attempt;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import in.jeeplatform.backend.consent.ConsentException;
import in.jeeplatform.backend.consent.ConsentService;
import in.jeeplatform.backend.scoring.ScoringService;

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
    private static final List<String> ANSWER_STATES = List.of("NOT_VISITED", "NOT_ANSWERED", "ANSWERED", "MARKED",
            "ANSWERED_MARKED");
    static final String ALREADY_WRITTEN_MESSAGE = "You have already submitted this test";
    private static final String ENDED_MESSAGE = "This test has ended";
    // Start times are shown on the schedule the admin set, which is in Indian time.
    private static final ZoneId DISPLAY_ZONE = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter CLOCK_TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final Duration SAVE_GRACE = Duration.ofSeconds(30);

    private final AttemptRepository repository;
    private final ConsentService consentService;
    private final AnswerValidator answerValidator;
    private final ScoringService scoringService;
    private final Clock clock;

    AttemptService(AttemptRepository repository, ConsentService consentService, AnswerValidator answerValidator,
            ScoringService scoringService, Clock clock) {
        this.repository = repository;
        this.consentService = consentService;
        this.answerValidator = answerValidator;
        this.scoringService = scoringService;
        this.clock = clock;
    }

    @Transactional
    public StartResult startOrResume(long studentId, long testId) {
        requireConsent(studentId);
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

    /**
     * Starts a live test inside its window. Everyone's attempt ends when the window ends, so a late start gets
     * less time than the test's duration.
     */
    @Transactional
    public StartResult startLive(long studentId, long liveTestId) {
        requireConsent(studentId);
        AttemptRepository.LiveTestRow liveTest = repository.findLiveTest(liveTestId)
                .orElseThrow(() -> new AttemptNotFoundException("Live test not found"));

        repository.lockStudent(studentId);
        var existing = repository.findByLiveTest(studentId, liveTestId);
        if (existing.isPresent()) {
            return resumeLive(existing.get());
        }
        Instant startedAt = clock.instant();
        requireInsideWindow(liveTest, startedAt);
        long attemptId = repository.insertLive(studentId, liveTest.testId(), liveTestId, startedAt,
                liveTest.endsAt());
        return new StartResult(load(repository.findOwned(attemptId, studentId).orElseThrow()), true);
    }

    // Opening the test again after a drop must work even once the window has closed; the job submits it.
    private StartResult resumeLive(AttemptRepository.AttemptRow attempt) {
        if (!attempt.status().equals("IN_PROGRESS")) {
            throw new AttemptClosedException(ALREADY_WRITTEN_MESSAGE);
        }
        return new StartResult(load(attempt), false);
    }

    private static void requireInsideWindow(AttemptRepository.LiveTestRow liveTest, Instant now) {
        if (now.isBefore(liveTest.startsAt())) {
            String startTime = CLOCK_TIME.format(liveTest.startsAt().atZone(DISPLAY_ZONE));
            throw new LiveTestWindowException("This test starts at " + startTime);
        }
        if (!now.isBefore(liveTest.endsAt())) {
            throw new LiveTestWindowException(ENDED_MESSAGE);
        }
    }

    private void requireConsent(long studentId) {
        if (!consentService.hasActiveConsent(studentId)) {
            throw new ConsentException(HttpStatus.FORBIDDEN, "CONSENT_REQUIRED", CONSENT_NEEDED_MESSAGE);
        }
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

    /** Submitting twice returns the first result and changes nothing. */
    @Transactional
    public SubmitResponse submit(long studentId, long attemptId) {
        AttemptRepository.AttemptRow attempt = repository.findOwnedForUpdate(attemptId, studentId)
                .orElseThrow(() -> new AttemptNotFoundException("Attempt not found"));
        // The browser submits when its timer hits zero; that is a timed-out close, not a manual one.
        boolean timeIsUp = !attempt.endsAt().isAfter(clock.instant());
        return closeAttempt(attempt, timeIsUp ? "AUTO_SUBMITTED" : "SUBMITTED");
    }

    @Transactional(readOnly = true)
    public List<Long> findAttemptIdsPastEnd() {
        return repository.findInProgressEndedBefore(clock.instant());
    }

    /** Returns true only when this call was the one that closed the attempt. */
    @Transactional
    public boolean autoSubmit(long attemptId) {
        // Locking first means a student's own submit and the job cannot both close the attempt.
        return repository.findForUpdate(attemptId)
                .filter(attempt -> attempt.status().equals("IN_PROGRESS"))
                .filter(attempt -> !attempt.endsAt().isAfter(clock.instant()))
                .map(attempt -> {
                    closeAttempt(attempt, "AUTO_SUBMITTED");
                    return true;
                }).orElse(false);
    }

    private SubmitResponse closeAttempt(AttemptRepository.AttemptRow attempt, String finalStatus) {
        String status = attempt.status();
        Instant submittedAt;
        if (status.equals("IN_PROGRESS")) {
            // PostgreSQL keeps microseconds; a repeat submit reads the stored value and must return the same time.
            submittedAt = clock.instant().truncatedTo(ChronoUnit.MICROS);
            repository.markSubmitted(attempt.id(), finalStatus, submittedAt);
            // Same transaction as the close, so an attempt is never submitted without its score.
            scoringService.scoreAttempt(attempt.id());
            status = finalStatus;
        } else {
            submittedAt = repository.findSubmittedAt(attempt.id());
        }
        return summarise(attempt, status, submittedAt);
    }

    private SubmitResponse summarise(AttemptRepository.AttemptRow attempt, String status, Instant submittedAt) {
        int total = repository.countQuestions(attempt.testId());
        Map<String, Integer> saved = repository.countSavedByState(attempt.id());
        int savedTotal = saved.values().stream().mapToInt(Integer::intValue).sum();
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String state : ANSWER_STATES) {
            counts.put(state, saved.getOrDefault(state, 0));
        }
        // A question with no saved row was never opened.
        counts.merge("NOT_VISITED", Math.max(0, total - savedTotal), Integer::sum);
        return new SubmitResponse(attempt.id(), status, submittedAt, total, counts);
    }

    private AttemptResponse load(AttemptRepository.AttemptRow attempt) {
        Instant now = clock.instant();
        long secondsRemaining = Math.max(0, Duration.between(now, attempt.endsAt()).toSeconds());
        return new AttemptResponse(attempt.id(), attempt.testId(), attempt.testTitle(), attempt.status(),
                attempt.startedAt(), attempt.endsAt(), now, secondsRemaining,
                repository.findQuestions(attempt.testId()), repository.findResponses(attempt.id()));
    }
}
