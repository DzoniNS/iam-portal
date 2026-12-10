package rs.metropolitan.iam.reporting;

import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import rs.metropolitan.iam.audit.dto.*;
import rs.metropolitan.iam.audit.model.*;
import rs.metropolitan.iam.audit.repository.AuditLogRepository;
import rs.metropolitan.iam.audit.service.AuditService;
import rs.metropolitan.iam.identity.model.*;
import rs.metropolitan.iam.identity.repository.*;
import rs.metropolitan.iam.security.DatabaseUserDetailsService;
import static org.junit.jupiter.api.Assertions.*;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class ReportingIntegrationTest extends rs.metropolitan.iam.IsolatedPostgresTest {
    @Autowired AuditService audit;
    @Autowired AuditLogRepository logs;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired DatabaseUserDetailsService details;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;
    @Autowired MockMvc mvc;
    final Map<String, Long> ids = new HashMap<>();

    @BeforeEach void setup() {
        clean();
        tx.executeWithoutResult(s -> {
            for (RoleName role : RoleName.values()) roles.save(new Role(role));
            seed("admin", RoleName.IAM_ADMIN); seed("security", RoleName.IT_SECURITY);
            seed("auditor", RoleName.AUDITOR); seed("manager", RoleName.MANAGER);
            seed("employee", RoleName.EMPLOYEE); seed("other", RoleName.EMPLOYEE);
            users.findById(ids.get("employee")).orElseThrow().assignManager(users.findById(ids.get("manager")).orElseThrow());
        });
        login("admin");
    }
    @AfterEach void after() { SecurityContextHolder.clearContext(); clean(); }
    void clean() {
        if (!"iam_test".equals(jdbc.queryForObject("select current_database()", String.class)))
            throw new IllegalStateException("Refusing non-test database");
        jdbc.execute("truncate audit_logs, access_grants, access_requests, user_roles, resources, roles, users restart identity cascade");
    }
    void seed(String name, RoleName role) {
        var u = new User(name, name + "@example.test", "Test " + name);
        u.addRole(roles.findByName(role).orElseThrow());
        u.changePasswordHash(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(4).encode(UUID.randomUUID().toString()));
        ids.put(name, users.save(u).getId());
    }
    Authentication auth(String name) {
        var p = details.loadUserByUsername(name);
        return new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities());
    }
    void login(String name) { SecurityContextHolder.getContext().setAuthentication(auth(name)); }
    AuditFilter filter(String q, AuditAction a, AuditSubjectType t, Long id, LocalDate from, LocalDate to, int page) {
        return new AuditFilter(q, a, t, id, from, to, page);
    }
    AuditFilter all() { return filter("", null, null, null, null, null, 0); }
    void auditRows() {
        for (int i = 0; i < 25; i++) {
            jdbc.update("insert into audit_logs(actor_id,action,subject_type,subject_id,occurred_at,details) values (?, 'ROLE_ASSIGNED', 'USER', ?, ?, 'role=EMPLOYEE')",
                ids.get("admin"), i + 1, java.sql.Timestamp.from(Instant.parse("2026-01-01T12:00:00Z").plusSeconds(i * 86400L)));
        }
    }
    @Test void auditSearchFiltersSortAndPagination() {
        auditRows();
        var page = audit.search(all()); assertEquals(25, page.getTotalElements()); assertEquals(20, page.getNumberOfElements());
        assertEquals(25L, page.getContent().getFirst().subjectId());
        assertEquals(5, audit.search(filter("", null, null, null, null, null, 1)).getNumberOfElements());
        assertEquals(1, audit.search(filter("ADMIN", AuditAction.ROLE_ASSIGNED, AuditSubjectType.USER, 4L, null, null, 0)).getTotalElements());
        assertEquals(1, audit.search(filter("25", null, null, null, null, null, 0)).getTotalElements());
        assertEquals(2, audit.search(filter("", null, null, null, LocalDate.of(2026,1,2), LocalDate.of(2026,1,3), 0)).getTotalElements());
        assertTrue(audit.search(filter("", AuditAction.REQUEST_REVOKED, null, null, null, null, 0)).isEmpty());
        assertTrue(audit.search(filter("missing", null, null, null, null, null, 0)).isEmpty());
        assertEquals(10, audit.latest().size());
        assertEquals(RoleName.EMPLOYEE, page.getContent().getFirst().detailRole());
    }
    @Test void auditReadAllowedRolesAndMutationsAlwaysDenied() throws Exception {
        auditRows();
        for (String name : List.of("admin", "security", "auditor")) {
            login(name); assertEquals(25, audit.search(all()).getTotalElements());
            mvc.perform(get("/audit").with(authentication(auth(name)))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Dodela uloge")));
            for (String method : List.of("POST", "PUT", "PATCH", "DELETE"))
                mvc.perform(request(org.springframework.http.HttpMethod.valueOf(method), "/audit").with(authentication(auth(name))).with(csrf()))
                    .andExpect(status().isForbidden());
        }
        for (String name : List.of("employee", "manager")) {
            login(name); assertThrows(AccessDeniedException.class, () -> audit.search(all()));
            assertThrows(AccessDeniedException.class, () -> audit.latest());
            mvc.perform(get("/audit").with(authentication(auth(name)))).andExpect(status().isForbidden());
        }
        mvc.perform(get("/audit").with(anonymous())).andExpect(redirectedUrl("/login"));
    }
    @Test void staleRoleAndInactiveAccountAreDenied() {
        login("auditor");
        tx.executeWithoutResult(s -> users.findById(ids.get("auditor")).orElseThrow().replaceRoles(Set.of()));
        assertThrows(AccessDeniedException.class, () -> audit.search(all()));
        login("admin"); tx.executeWithoutResult(s -> users.findById(ids.get("admin")).orElseThrow().deactivate());
        assertThrows(AccessDeniedException.class, () -> audit.latest());
    }
    @Test void arbitraryDetailsNeverReachHtmlOrDto() throws Exception {
        String marker = "PRIVATE_TEST_MARKER_" + UUID.randomUUID();
        tx.executeWithoutResult(s -> logs.save(new AuditLog(users.findById(ids.get("admin")).orElseThrow(),
            AuditAction.PASSWORD_RESET, AuditSubjectType.USER, ids.get("employee"), marker)));
        assertNull(audit.search(all()).getContent().getFirst().detailRole());
        mvc.perform(get("/audit").with(authentication(auth("admin")))).andExpect(status().isOk())
            .andExpect(content().string(not(containsString(marker))))
            .andExpect(content().string(not(containsString("$2a$"))));
    }
    @Test void validatesHttpFilters() throws Exception {
        for (String[] invalid : List.of(new String[]{"page","-1"}, new String[]{"page","100001"},
                new String[]{"subjectId","0"}, new String[]{"q","x".repeat(201)}, new String[]{"action","INVALID"}, new String[]{"from","bad-date"}))
            mvc.perform(get("/audit").param(invalid[0], invalid[1]).with(authentication(auth("admin"))))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/audit").param("from","2026-02-01").param("to","2026-01-01").with(authentication(auth("admin"))))
            .andExpect(status().isBadRequest());
    }
}
