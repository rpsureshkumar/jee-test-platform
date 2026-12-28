package in.jeeplatform.backend.result;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResultService {

    static final String NOT_FOUND_MESSAGE = "Result not found";
    static final String NOT_SUBMITTED_MESSAGE = "Submit the test to see your result";
    static final String LIVE_HELD_MESSAGE = "The result will be shown when the live test ends";

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final ResultRepository repository;
    private final Clock clock;

    ResultService(ResultRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ResultResponse getResult(long studentId, long attemptId) {
        ResultRepository.AttemptHeader attempt = repository.findOwnedHeader(attemptId, studentId)
                .orElseThrow(() -> new ResultNotFoundException(NOT_FOUND_MESSAGE));
        if (attempt.status().equals("IN_PROGRESS")) {
            throw new ResultNotReadyException(NOT_SUBMITTED_MESSAGE);
        }
        // Everyone in a live test sees results together, so early finishers cannot share answers.
        if (attempt.liveTestEndsAt() != null && clock.instant().isBefore(attempt.liveTestEndsAt())) {
            throw new ResultNotReadyException(LIVE_HELD_MESSAGE);
        }
        List<ResultResponse.QuestionResult> questions = repository.findQuestionResults(attemptId);
        return new ResultResponse(attempt.id(), attempt.testTitle(), attempt.status(), attempt.submittedAt(),
                attempt.liveTestId(), repository.sumMarks(attemptId), breakdown(questions), subjects(questions), questions);
    }

    private List<ResultResponse.SubjectResult> subjects(List<ResultResponse.QuestionResult> questions) {
        return group(questions, ResultResponse.QuestionResult::subject).entrySet().stream()
                .map(entry -> new ResultResponse.SubjectResult(entry.getKey(), marksOf(entry.getValue()),
                        breakdown(entry.getValue()), sections(entry.getValue())))
                .toList();
    }

    private List<ResultResponse.SectionResult> sections(List<ResultResponse.QuestionResult> subjectQuestions) {
        return group(subjectQuestions, ResultResponse.QuestionResult::sectionId).values().stream()
                .map(list -> new ResultResponse.SectionResult(list.get(0).sectionId(), list.get(0).section(),
                        marksOf(list), breakdown(list)))
                .toList();
    }

    private static <K> Map<K, List<ResultResponse.QuestionResult>> group(
            List<ResultResponse.QuestionResult> questions, Function<ResultResponse.QuestionResult, K> key) {
        return questions.stream().collect(Collectors.groupingBy(key, LinkedHashMap::new, Collectors.toList()));
    }

    private static BigDecimal marksOf(List<ResultResponse.QuestionResult> questions) {
        return questions.stream().map(ResultResponse.QuestionResult::marks).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static ResultResponse.Breakdown breakdown(List<ResultResponse.QuestionResult> questions) {
        int correct = count(questions, "CORRECT");
        int wrong = count(questions, "WRONG");
        int partial = count(questions, "PARTIAL");
        int unattempted = count(questions, "UNATTEMPTED");
        int attempted = correct + wrong + partial;
        // Accuracy is of attempted questions, so leaving questions blank does not lower it.
        BigDecimal accuracy = attempted == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(correct).multiply(HUNDRED).divide(BigDecimal.valueOf(attempted), 1,
                        RoundingMode.HALF_UP);
        int timeSpent = questions.stream().mapToInt(ResultResponse.QuestionResult::timeSpentSeconds).sum();
        BigDecimal secondsPerQuestion = questions.isEmpty() ? BigDecimal.ZERO
                : BigDecimal.valueOf(timeSpent).divide(BigDecimal.valueOf(questions.size()), 1, RoundingMode.HALF_UP);
        return new ResultResponse.Breakdown(questions.size(), correct, wrong, partial, unattempted, accuracy,
                timeSpent, secondsPerQuestion);
    }

    private static int count(List<ResultResponse.QuestionResult> questions, String outcome) {
        return (int) questions.stream().filter(question -> question.outcome().equals(outcome)).count();
    }
}
