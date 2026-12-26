package in.jeeplatform.backend.audit;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class AuditLogRepository {

    private final JdbcTemplate jdbc;

    AuditLogRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    void insert(long actorId, String action, String targetType, long targetId) {
        jdbc.update("insert into audit_log (actor_id, action, target_type, target_id) values (?, ?, ?, ?)", actorId,
                action, targetType, targetId);
    }

    // id breaks ties so entries written in the same instant keep a stable order between pages.
    List<AuditEntryResponse> findPage(int limit, long offset) {
        return jdbc.query("""
                select id, actor_id, action, target_type, target_id, occurred_at
                from audit_log order by occurred_at desc, id desc limit ? offset ?
                """, (rs, rowNumber) -> new AuditEntryResponse(rs.getLong("id"), rs.getLong("actor_id"),
                rs.getString("action"), rs.getString("target_type"), rs.getLong("target_id"),
                rs.getTimestamp("occurred_at").toInstant()), limit, offset);
    }

    long count() {
        Long total = jdbc.queryForObject("select count(*) from audit_log", Long.class);
        return total == null ? 0 : total;
    }
}
