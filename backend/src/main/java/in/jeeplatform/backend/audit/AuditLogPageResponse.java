package in.jeeplatform.backend.audit;

import java.util.List;

public record AuditLogPageResponse(List<AuditEntryResponse> entries, int page, int pageSize, long total) {
}
