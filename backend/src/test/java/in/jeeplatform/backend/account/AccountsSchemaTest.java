package in.jeeplatform.backend.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import in.jeeplatform.backend.PostgresTestConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@SpringBootTest(properties = {
        "ADMIN_EMAIL=admin@example.com", "ADMIN_PASSWORD=synthetic-test-password", "ADMIN_DISPLAY_NAME=Test Admin"})
@Import(PostgresTestConfiguration.class)
class AccountsSchemaTest {

    @Autowired
    private JdbcTemplate jdbc;

    private void insertStudentAccount(String email) {
        jdbc.update("insert into accounts (role, email, password_hash, display_name) values ('STUDENT', ?, 'x', 'S')", email);
    }

    @Test
    void migrationsCreateTablesAndSeedFreePlan() {
        Integer tables = jdbc.queryForObject("""
                select count(*) from information_schema.tables
                where table_schema = 'public' and table_name in ('accounts','students','plans','account_plans')
                """, Integer.class);
        assertThat(tables).isEqualTo(4);
        assertThat(jdbc.queryForObject("select count(*) from plans where code = 'free'", Integer.class)).isEqualTo(1);
    }

    @Test
    void sameEmailInDifferentCaseIsRejected() {
        insertStudentAccount("a@b.com");
        assertThatThrownBy(() -> insertStudentAccount("A@B.COM")).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void invalidRoleIsRejected() {
        assertThatThrownBy(() -> jdbc.update(
                "insert into accounts (role, email, password_hash, display_name) values ('TEACHER','t@b.com','x','T')"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void studentWithoutParentContactIsRejected() {
        insertStudentAccount("kid@b.com");
        Long id = jdbc.queryForObject("select id from accounts where email = 'kid@b.com'", Long.class);
        assertThatThrownBy(() -> jdbc.update(
                "insert into students (account_id, target_exam, target_year, parent_name) values (?, 'MAIN', 2027, 'P')", id))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void adminIsCreatedFromEnvironmentWithHashedPassword() {
        String hash = jdbc.queryForObject("select password_hash from accounts where role = 'ADMIN'", String.class);
        assertThat(hash).isNotEqualTo("synthetic-test-password");
        assertThat(new BCryptPasswordEncoder().matches("synthetic-test-password", hash)).isTrue();
    }
}
