package in.jeeplatform.backend.paper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.TreeMap;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChapterTestService {

    static final int MINUTES_PER_QUESTION = 2;
    static final int RECENT_ATTEMPTS_TO_AVOID = 3;

    private final ChapterTestRepository repository;
    private final RecentAttemptQuestions recentAttemptQuestions;
    private final QuestionMixSelector selector;

    @Autowired
    ChapterTestService(ChapterTestRepository repository, RecentAttemptQuestions recentAttemptQuestions) {
        this(repository, recentAttemptQuestions, new SplittableRandom());
    }

    ChapterTestService(ChapterTestRepository repository, RecentAttemptQuestions recentAttemptQuestions,
            RandomGenerator random) {
        this.repository = repository;
        this.recentAttemptQuestions = recentAttemptQuestions;
        this.selector = new QuestionMixSelector(random);
    }

    @Transactional
    public ChapterTestResponse createChapterTest(long studentId, ChapterTestRequest request) {
        List<String> chapters = request.chapters().stream().map(String::trim).distinct().toList();
        List<QuestionCandidate> available = repository.findApprovedQuestions(request.subject().trim(), chapters);
        int count = request.questionCount();
        if (available.size() < count) {
            throw new InsufficientQuestionsException(available.size());
        }

        Set<String> recentlySeen = recentAttemptQuestions.questionIdsInLastAttempts(studentId,
                RECENT_ATTEMPTS_TO_AVOID);
        List<QuestionCandidate> unseen = available.stream()
                .filter(candidate -> !recentlySeen.contains(candidate.questionId())).toList();
        List<QuestionCandidate> chosen = selector.select(unseen, available, count);

        return store(studentId, request, chapters, chosen);
    }

    private ChapterTestResponse store(long studentId, ChapterTestRequest request, List<String> chapters,
            List<QuestionCandidate> chosen) {
        String subject = request.subject().trim();
        int duration = chosen.size() * MINUTES_PER_QUESTION;
        String title = subject + " chapter test: " + String.join(", ", chapters);
        long testId = repository.insertTest(title.length() > 200 ? title.substring(0, 200) : title, request.pattern(),
                duration, studentId);

        Map<String, List<QuestionCandidate>> byType = chosen.stream().collect(Collectors.groupingBy(
                QuestionCandidate::type, () -> new TreeMap<>(Comparator.comparingInt(SectionMarking::typeOrder)),
                Collectors.toList()));
        List<ChapterTestResponse.Section> sections = new ArrayList<>();
        int sectionPosition = 1;
        for (Map.Entry<String, List<QuestionCandidate>> entry : byType.entrySet()) {
            Map<String, Object> scheme = SectionMarking.schemeFor(entry.getKey(), request.pattern());
            long sectionId = repository.insertSection(testId, subject, SectionMarking.sectionName(entry.getKey()),
                    sectionPosition++, scheme);
            int questionPosition = 1;
            for (QuestionCandidate candidate : entry.getValue()) {
                repository.insertQuestion(sectionId, questionPosition++, candidate.rowId());
            }
            sections.add(new ChapterTestResponse.Section(SectionMarking.sectionName(entry.getKey()), scheme,
                    entry.getValue().stream().map(QuestionCandidate::rowId).toList()));
        }
        return new ChapterTestResponse(testId, title, "CHAPTER", request.pattern(), duration, chosen.size(),
                sections);
    }
}
