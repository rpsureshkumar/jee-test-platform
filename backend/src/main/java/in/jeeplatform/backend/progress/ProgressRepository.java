package in.jeeplatform.backend.progress;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class ProgressRepository {

    record AttemptTotal(long attemptId, long testId, String testTitle, Instant submittedAt, BigDecimal marks,
            BigDecimal maxMarks) {
    }

    record SubjectTotal(long attemptId, String subject, BigDecimal marks, BigDecimal maxMarks) {
    }

    record ChapterTally(String subject, String chapter, int questionsSeen, int correctCount) {
    }

    private final JdbcTemplate jdbc;

    ProgressRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    boolean studentExists(long studentId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "select exists (select 1 from students where account_id = ?)", Boolean.class, studentId));
    }

    /** Scored attempts, oldest first. The maximum is the "correct" marks of every question in the paper. */
    List<AttemptTotal> findAttemptTotals(long studentId) {
        return jdbc.query("""
                select a.id, a.test_id, t.title, a.submitted_at,
                       coalesce((select sum(m.marks) from attempt_subject_scores m where m.attempt_id = a.id), 0) as marks,
                       (select coalesce(sum((s.marking_scheme ->> 'correct')::numeric), 0)
                        from test_sections s join test_questions tq on tq.test_section_id = s.id
                        where s.test_id = a.test_id) as max_marks
                from attempts a
                join tests t on t.id = a.test_id
                where a.student_id = ? and a.status in ('SUBMITTED', 'AUTO_SUBMITTED')
                  and exists (select 1 from attempt_subject_scores x where x.attempt_id = a.id)
                order by a.submitted_at, a.id
                """, (rs, row) -> new AttemptTotal(rs.getLong("id"), rs.getLong("test_id"),
                rs.getString("title"), rs.getTimestamp("submitted_at").toInstant(), rs.getBigDecimal("marks"),
                rs.getBigDecimal("max_marks")), studentId);
    }

    List<SubjectTotal> findSubjectTotals(long studentId) {
        return jdbc.query("""
                select m.attempt_id, m.subject, m.marks,
                       (select coalesce(sum((s.marking_scheme ->> 'correct')::numeric), 0)
                        from test_sections s join test_questions tq on tq.test_section_id = s.id
                        where s.test_id = a.test_id and s.subject = m.subject) as max_marks
                from attempt_subject_scores m
                join attempts a on a.id = m.attempt_id
                where a.student_id = ? and a.status in ('SUBMITTED', 'AUTO_SUBMITTED')
                order by m.attempt_id, m.subject
                """, (rs, row) -> new SubjectTotal(rs.getLong("attempt_id"),
                rs.getString("subject"), rs.getBigDecimal("marks"), rs.getBigDecimal("max_marks")), studentId);
    }

    /** The ids of the student's latest scored attempts, newest first. */
    List<Long> findLatestAttemptIds(long studentId, int limit) {
        return jdbc.queryForList("""
                select a.id from attempts a
                where a.student_id = ? and a.status in ('SUBMITTED', 'AUTO_SUBMITTED')
                  and exists (select 1 from attempt_question_scores x where x.attempt_id = a.id)
                order by a.submitted_at desc, a.id desc
                limit ?
                """, Long.class, studentId, limit);
    }

    /** A question counts as seen when the student opened it; a question never visited says nothing about them. */
    List<ChapterTally> findChapterTallies(List<Long> attemptIds) {
        if (attemptIds.isEmpty()) {
            return List.of();
        }
        String placeholders = String.join(",", attemptIds.stream().map(id -> "?").toList());
        return jdbc.query("""
                select q.subject, q.chapter, count(*) as seen,
                       count(*) filter (where qs.outcome = 'CORRECT') as correct
                from attempt_question_scores qs
                join questions q on q.id = qs.question_id
                join attempt_answers aa on aa.attempt_id = qs.attempt_id and aa.question_id = qs.question_id
                where qs.attempt_id in (%s) and aa.state <> 'NOT_VISITED'
                group by q.subject, q.chapter
                """.formatted(placeholders), (rs, row) -> new ChapterTally(rs.getString("subject"),
                rs.getString("chapter"), rs.getInt("seen"), rs.getInt("correct")), attemptIds.toArray());
    }
}
