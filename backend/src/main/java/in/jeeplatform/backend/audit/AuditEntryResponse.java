package in.jeeplatform.backend.audit;

import java.time.Instant;

/** One line of the audit log. Ids only: names and contact details are never copied into the log. */
public record AuditEntryResponse(long id, long actorId, String action, String targetType, long targetId,
        Instant occurredAt) {
}
