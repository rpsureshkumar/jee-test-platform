package in.jeeplatform.backend.audit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditLogService {

    public static final int PAGE_SIZE = 50;
    private static final String STUDENT = "STUDENT";

    private final AuditLogRepository entries;

    AuditLogService(AuditLogRepository entries) {
        this.entries = entries;
    }

    /** Joins the caller's transaction, so a change and its log line are saved together or not at all. */
    @Transactional
    public void record(long actorId, AuditAction action, String targetType, long targetId) {
        entries.insert(actorId, action.name(), targetType, targetId);
    }

    public void recordStudentAction(long actorId, AuditAction action, long studentId) {
        record(actorId, action, STUDENT, studentId);
    }

    /** Page numbers start at 0; a negative page is read as the first. */
    public AuditLogPageResponse findPage(int page) {
        int safePage = Math.max(page, 0);
        return new AuditLogPageResponse(entries.findPage(PAGE_SIZE, (long) safePage * PAGE_SIZE), safePage,
                PAGE_SIZE, entries.count());
    }
}
