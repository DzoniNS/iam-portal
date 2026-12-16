package rs.metropolitan.iam.security;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class AuditDatabaseProtectionTest extends rs.metropolitan.iam.IsolatedPostgresTest {
    @Autowired DataSource dataSource;

    @Test void securityVersionMigrationPreservesOldRowsAndIsRepeatable() throws Exception {
        try (Connection c = dataSource.getConnection()) {
            c.setAutoCommit(false);
            try (var sql = c.createStatement()) {
                var database = sql.executeQuery("select current_database()"); database.next();
                assertEquals("iam_test", database.getString(1));
                sql.execute("create schema migration_review");
                sql.execute("create table migration_review.users(id bigint primary key, username varchar(80))");
                sql.execute("insert into migration_review.users values (1,'preserved-user')");
                String migration = Files.readString(Path.of("docs/database/005_session_security_version.sql"))
                    .replace("public.users", "migration_review.users").replace("BEGIN;", "").replace("COMMIT;", "");
                sql.execute(migration); sql.execute(migration);
                var row = sql.executeQuery("select username,security_version from migration_review.users where id=1");
                assertTrue(row.next()); assertEquals("preserved-user", row.getString(1)); assertEquals(0, row.getLong(2));
                assertFalse(row.next());
            } finally { c.rollback(); }
        }
    }

    @Test void applicationCanAppendAndReadButCannotRewriteAuditOrRegainOwnership() throws Exception {
        try (Connection c = dataSource.getConnection()) {
            c.setAutoCommit(false);
            try (var sql = c.createStatement()) {
                var database = sql.executeQuery("select current_database()"); database.next();
                assertEquals("iam_test", database.getString(1));
                sql.execute("create role iam_review_app nologin");
                String script = Files.readString(Path.of("docs/database/006_application_privileges.sql"))
                    .replace("iam_user", "iam_review_app").replace("iam_owner", "iam_review_owner")
                    .replace("BEGIN;", "").replace("COMMIT;", "");
                sql.execute(script);
                // Applying the same procedure twice must preserve data and privileges.
                sql.execute(script);
                sql.execute("insert into users(username,email,full_name,status,security_version) values ('audit-privilege-test','audit@example.test','Test','ACTIVE',0)");
                sql.execute("set session authorization iam_review_app");
                sql.execute("insert into audit_logs(actor_id,action,subject_type,subject_id,occurred_at) select id,'USER_CREATED','USER',id,current_timestamp from users where username='audit-privilege-test'");
                var count = sql.executeQuery("select count(*) from audit_logs"); count.next();
                assertTrue(count.getInt(1) >= 1);
                for (String forbidden : new String[]{
                    "update audit_logs set details='tampered'", "delete from audit_logs", "truncate audit_logs",
                    "alter table audit_logs add column tampered boolean", "drop table audit_logs",
                    "set local role iam_review_owner",
                    "create table public.tampered(id int)", "select setval('audit_logs_id_seq', 1)"}) {
                    var savepoint = c.setSavepoint();
                    assertThrows(SQLException.class, () -> { try (var attempt = c.createStatement()) { attempt.execute(forbidden); } }, forbidden);
                    c.rollback(savepoint);
                }
                // PostgreSQL may warn rather than throw for a GRANT without grant option.
                sql.execute("grant update on audit_logs to iam_review_app");
                var privilege = sql.executeQuery("select has_table_privilege(current_user,'audit_logs','UPDATE')");
                privilege.next(); assertFalse(privilege.getBoolean(1));
            } finally { c.rollback(); }
        }
    }
}
