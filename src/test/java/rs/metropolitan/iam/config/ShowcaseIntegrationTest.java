package rs.metropolitan.iam.config;

import java.util.UUID;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest @ActiveProfiles("test")
class ShowcaseIntegrationTest extends rs.metropolitan.iam.IsolatedPostgresTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;
    JdbcTemplate isolated;
    MockEnvironment environment;
    ShowcaseInitializer initializer;
    @BeforeEach void setup() {
        clean(); isolated=spy(jdbc);
        // Only the name guard is simulated; all fixture SQL runs on isolated iam_test.
        doReturn("iam_showcase").when(isolated).queryForObject("select current_database()",String.class);
        environment=new MockEnvironment().withProperty("IAM_DEMO_PASSWORD",UUID.randomUUID().toString());
        initializer=new ShowcaseInitializer(isolated,new BCryptPasswordEncoder(4),environment);
    }
    @AfterEach void after() { clean(); }
    void clean() {
        if (!"iam_test".equals(jdbc.queryForObject("select current_database()",String.class))) throw new IllegalStateException();
        jdbc.execute("truncate audit_logs,access_grants,access_requests,user_roles,resources,roles,users restart identity cascade");
    }
    void run() { tx.executeWithoutResult(s -> initializer.run(null)); }
    long count(String table) { return jdbc.queryForObject("select count(*) from "+table,Long.class); }
    @Test void completeFixtureHasExpectedCountsDatesAndValidRelationships() {
        run(); assertEquals(15,count("users")); assertEquals(5,count("roles")); assertEquals(10,count("resources"));
        assertEquals(30,count("access_requests")); assertEquals(12,count("access_grants")); assertEquals(91,count("audit_logs"));
        for (var expected:java.util.Map.of("SUBMITTED",6,"APPROVED",5,"COMPLETED",12,"REJECTED",4,"REVOKED",3).entrySet())
            assertEquals(expected.getValue(),jdbc.queryForObject("select count(*) from access_requests where status=?",Integer.class,expected.getKey()));
        assertEquals(30,jdbc.queryForObject("select count(distinct (submitted_at at time zone 'UTC')::date) from access_requests",Integer.class));
        assertEquals(0,jdbc.queryForObject("select count(*) from access_requests r join users u on u.id=r.requester_id where r.decided_by_id is not null and (r.decided_by_id=r.requester_id or r.decided_by_id<>u.manager_id or r.decided_at<r.submitted_at)",Integer.class));
        assertEquals(0,jdbc.queryForObject("select count(*) from access_grants g join access_requests r on r.id=g.request_id where r.status<>'COMPLETED' or g.granted_at<r.decided_at",Integer.class));
        assertEquals(0,jdbc.queryForObject("select count(*) from (select requester_id,resource_id from access_requests group by requester_id,resource_id having count(*)>1) duplicates",Integer.class));
        assertEquals(7,jdbc.queryForObject("select count(*) from resources where id not in (select resource_id from access_requests r join users u on u.id=r.requester_id where u.username='stefan')",Integer.class));
    }
    @Test void restartPreservesPasswordChangesAndDoesNotDuplicateData() {
        run(); String changed=new BCryptPasswordEncoder(4).encode(UUID.randomUUID().toString());
        jdbc.update("update users set password_hash=?,security_version=security_version+1 where username='stefan'",changed);
        environment.setProperty("IAM_DEMO_PASSWORD",""); run();
        assertEquals(changed,jdbc.queryForObject("select password_hash from users where username='stefan'",String.class));
        assertEquals(30,count("access_requests")); assertEquals(91,count("audit_logs"));
    }
    @Test void mainDatabaseIsRejectedBeforeAnyWrite() {
        doReturn("iam_db").when(isolated).queryForObject("select current_database()",String.class);
        assertThrows(IllegalStateException.class,this::run); assertEquals(0,count("users"));
    }
    @Test void existingDataIsNeverAdoptedOrModified() {
        jdbc.update("insert into roles(name) values ('EMPLOYEE')");
        assertThrows(IllegalStateException.class,this::run); assertEquals(1,count("roles")); assertEquals(0,count("users"));
    }
    @Test void invalidPasswordLeavesDatabaseEmpty() {
        environment.setProperty("IAM_DEMO_PASSWORD","short"); assertThrows(IllegalStateException.class,this::run);
        assertEquals(0,count("roles"));
    }
    @Test void failureRollsBackEntireFixtureIncludingMarker() {
        assertThrows(IllegalStateException.class,()->tx.executeWithoutResult(s->{initializer.run(null);throw new IllegalStateException("Simulated failure");}));
        assertEquals(0,count("users")); assertEquals(0,count("audit_logs")); run(); assertEquals(30,count("access_requests"));
    }
}
