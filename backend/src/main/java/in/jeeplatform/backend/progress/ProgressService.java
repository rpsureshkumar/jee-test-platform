package in.jeeplatform.backend.progress;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import in.jeeplatform.backend.progress.ProgressRepository.AttemptTotal;
import in.jeeplatform.backend.progress.ProgressRepository.ChapterTally;
import in.jeeplatform.backend.progress.ProgressRepository.SubjectTotal;
import in.jeeplatform.backend.student.StudentNotFoundException;

import org.springframework.stereotype.Service;

@Service
public class ProgressService {

    static final int WEAK_CHAPTER_ATTEMPTS = 10;
    static final int WEAK_CHAPTER_MIN_QUESTIONS = 5;
    static final int WEAK_CHAPTER_LIMIT = 5;

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final ProgressRepository progressRepository;

    ProgressService(ProgressRepository progressRepository) {
        this.progressRepository = progressRepository;
    }

    public ProgressResponse findProgress(long studentId) {
        if (!progressRepository.studentExists(studentId)) {
            throw new StudentNotFoundException();
        }
        List<Long> latestAttemptIds = progressRepository.findLatestAttemptIds(studentId, WEAK_CHAPTER_ATTEMPTS);
        return new ProgressResponse(studentId, buildScorePoints(studentId),
                pickWeakChapters(progressRepository.findChapterTallies(latestAttemptIds)), latestAttemptIds.size());
    }

    List<ScorePoint> buildScorePoints(long studentId) {
        Map<Long, List<SubjectScorePoint>> subjectsByAttempt = progressRepository.findSubjectTotals(studentId)
                .stream().collect(Collectors.groupingBy(SubjectTotal::attemptId, Collectors.mapping(
                        total -> new SubjectScorePoint(total.subject(), total.marks(), total.maxMarks(),
                                percentage(total.marks(), total.maxMarks())), Collectors.toList())));
        return progressRepository.findAttemptTotals(studentId).stream()
                .map(total -> toScorePoint(total, subjectsByAttempt.getOrDefault(total.attemptId(), List.of())))
                .toList();
    }

    private ScorePoint toScorePoint(AttemptTotal total, List<SubjectScorePoint> subjects) {
        return new ScorePoint(total.attemptId(), total.testId(), total.testTitle(), total.submittedAt(),
                total.marks(), total.maxMarks(), percentage(total.marks(), total.maxMarks()), subjects);
    }

    /** Chapters with too few questions are left out: a figure from three questions would mislead. */
    List<WeakChapter> pickWeakChapters(List<ChapterTally> tallies) {
        return tallies.stream()
                .filter(tally -> tally.questionsSeen() >= WEAK_CHAPTER_MIN_QUESTIONS)
                .map(this::toWeakChapter)
                .sorted(Comparator.comparing(WeakChapter::accuracyPercentage)
                        .thenComparing(WeakChapter::subject).thenComparing(WeakChapter::chapter))
                .limit(WEAK_CHAPTER_LIMIT)
                .toList();
    }

    private WeakChapter toWeakChapter(ChapterTally tally) {
        BigDecimal accuracy = percentage(BigDecimal.valueOf(tally.correctCount()),
                BigDecimal.valueOf(tally.questionsSeen()));
        return new WeakChapter(tally.subject(), tally.chapter(), tally.questionsSeen(), tally.correctCount(),
                accuracy);
    }

    private static BigDecimal percentage(BigDecimal part, BigDecimal whole) {
        if (whole.signum() == 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return part.multiply(HUNDRED).divide(whole, 2, RoundingMode.HALF_UP);
    }
}
