package in.jeeplatform.backend.scoring;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ScoringService {

    private final ScoringRepository repository;
    private final QuestionScorer scorer;

    ScoringService(ScoringRepository repository, QuestionScorer scorer) {
        this.repository = repository;
        this.scorer = scorer;
    }

    /**
     * Scores the attempt again against the current answer key and keeps the old and new total with the reason.
     * One transaction per attempt, so a failure here leaves that attempt's earlier score untouched.
     */
    @Transactional
    public void rescoreAttempt(long attemptId, String questionId, String reason) {
        BigDecimal oldTotal = repository.findTotal(attemptId);
        scoreAttempt(attemptId);
        repository.insertRescore(attemptId, questionId, reason, oldTotal, repository.findTotal(attemptId));
    }

    public List<Long> findSubmittedAttemptIds(String questionId) {
        return repository.findSubmittedAttemptIds(questionId);
    }

    /** Scores every question of the attempt and stores marks per question, section and subject. */
    @Transactional
    public void scoreAttempt(long attemptId) {
        List<ScoringRepository.ScoredQuestion> scored = new ArrayList<>();
        Map<Long, BigDecimal> sectionMarks = new LinkedHashMap<>();
        Map<Long, String> sectionSubjects = new LinkedHashMap<>();
        Map<String, BigDecimal> subjectMarks = new LinkedHashMap<>();
        for (ScoringRepository.QuestionToScore question : repository.findQuestionsToScore(attemptId)) {
            QuestionScore score = scorer.score(question.type(), question.scheme(), question.answer(),
                    question.response());
            scored.add(new ScoringRepository.ScoredQuestion(question.questionId(), question.sectionId(),
                    question.subject(), score));
            sectionMarks.merge(question.sectionId(), score.marks(), BigDecimal::add);
            sectionSubjects.put(question.sectionId(), question.subject());
            subjectMarks.merge(question.subject(), score.marks(), BigDecimal::add);
        }
        repository.replaceScores(attemptId, scored, sectionMarks, sectionSubjects, subjectMarks);
    }
}
