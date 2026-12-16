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
    @Autowired rs.metropolitan.iam.reporting.service.StatisticsService statistics;
    @Autowired rs.metropolitan.iam.reporting.service.DashboardService dashboard;
    @Autowired rs.metropolitan.iam.reporting.repository.StatisticsRepository reports;
    @Autowired rs.metropolitan.iam.access.service.RequestService requests;
    @org.springframework.test.context.bean.override.mockito.MockitoBean Clock clock;
    final Map<String, Long> ids = new HashMap<>();

    @BeforeEach void setup() {
        org.mockito.Mockito.when(clock.withZone(ZoneOffset.UTC)).thenReturn(Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC));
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

    void sampleRequests() {
        jdbc.update("update users set status='INACTIVE' where id=?", ids.get("other"));
        jdbc.update("insert into resources(id,code,name,active) values (100,'TEST_A','Resurs A',true),(101,'TEST_B','Resurs B',false)");
        int id = 100;
        for (var status : rs.metropolitan.iam.access.model.RequestStatus.values()) {
            boolean decision = status == rs.metropolitan.iam.access.model.RequestStatus.APPROVED
                || status == rs.metropolitan.iam.access.model.RequestStatus.REJECTED || status == rs.metropolitan.iam.access.model.RequestStatus.COMPLETED;
            jdbc.update("insert into access_requests(id,version,requester_id,resource_id,justification,status,submitted_at,decided_by_id,decided_at,revoked_at) " +
                "values (?,0,?,100,'Synthetic fixture',?,'2026-12-10T10:00:00Z'::timestamptz,?,?,?)",
                id, ids.get("employee"), status.name(), decision ? ids.get("manager") : null,
                decision ? java.sql.Timestamp.from(Instant.parse("2026-12-10T11:00:00Z")) : null,
                status == rs.metropolitan.iam.access.model.RequestStatus.REVOKED ? java.sql.Timestamp.from(Instant.parse("2026-12-10T11:00:00Z")) : null);
            if (status == rs.metropolitan.iam.access.model.RequestStatus.COMPLETED)
                jdbc.update("insert into access_grants(request_id,granted_by_id,granted_at) values (?,?,'2026-12-10T11:30:00Z'::timestamptz)", id, ids.get("admin"));
            id++;
        }
        for (String name : List.of("other", "security"))
            jdbc.update("insert into access_requests(id,version,requester_id,resource_id,justification,status,submitted_at) " +
                "values (?,0,?,101,'Other request','SUBMITTED','2026-12-10T10:00:00Z'::timestamptz)", id++, ids.get(name));
        jdbc.update("insert into access_requests(id,version,requester_id,resource_id,justification,status,submitted_at,decided_by_id,decided_at) " +
            "values (200,0,?,100,'Old request','REJECTED','2026-11-10T10:00:00Z'::timestamptz,?,'2026-11-10T11:00:00Z'::timestamptz)", ids.get("employee"), ids.get("manager"));
    }

    @Test void globalStatisticsUsesAllFiveStatusesAndDatabaseCounts() {
        sampleRequests(); auditRows();
        var view = statistics.global();
        assertEquals(6, view.users().total()); assertEquals(5, view.users().active()); assertEquals(1, view.users().inactive());
        assertEquals(2, view.resources().total()); assertEquals(1, view.resources().active()); assertEquals(1, view.resources().inactive());
        assertEquals(8, view.totalRequests()); assertEquals(1, view.grants()); assertEquals(5, view.statuses().size());
        assertEquals(3, view.count(rs.metropolitan.iam.access.model.RequestStatus.SUBMITTED));
        assertEquals(2, view.count(rs.metropolitan.iam.access.model.RequestStatus.REJECTED));
        for (var status : List.of(rs.metropolitan.iam.access.model.RequestStatus.APPROVED,
                rs.metropolitan.iam.access.model.RequestStatus.COMPLETED, rs.metropolitan.iam.access.model.RequestStatus.REVOKED)) assertEquals(1, view.count(status));
        assertEquals("Resurs A", view.popular().getFirst().name()); assertEquals(6, view.popular().getFirst().count());
        assertEquals(30, view.daily().size()); assertEquals(LocalDate.of(2026,11,11), view.daily().getFirst().day());
        assertEquals(7, view.daily().getLast().count()); assertEquals(7, view.daily().stream().mapToLong(d -> d.count()).sum());
        assertEquals(10, view.latestAudit().size());
    }
    @Test void dailyBoundsAreUtcInclusiveAndMissingDaysAreZero() {
        sampleRequests();
        jdbc.update("update access_requests set submitted_at='2026-11-11T00:00:00Z'::timestamptz where id=200");
        assertEquals(1, statistics.global().daily().getFirst().count());
        jdbc.update("update access_requests set submitted_at='2026-12-11T00:00:00Z'::timestamptz where id=200");
        assertEquals(7, statistics.global().daily().stream().mapToLong(d -> d.count()).sum());
        assertTrue(statistics.global().daily().subList(0,29).stream().allMatch(d -> d.count() == 0));
    }
    @Test void emptyTablesAndEmptyPeriodHaveZeroCounts() {
        var view = statistics.global();
        assertEquals(0, view.totalRequests()); assertEquals(0, view.grants()); assertEquals(0, view.resources().total());
        assertEquals(5, view.statuses().size()); assertTrue(view.popular().isEmpty()); assertTrue(view.latestAudit().isEmpty());
        assertEquals(30, view.daily().size()); assertTrue(view.daily().stream().allMatch(d -> d.count() == 0));
        clean(); assertEquals(0, reports.users().total()); assertEquals(0, reports.resources().total());
        assertTrue(reports.globalCounts().stream().allMatch(c -> c.count() == 0));
        assertThrows(AccessDeniedException.class, () -> statistics.global());
    }
    @Test void employeeAndManagerNeverReceiveGlobalOrOthersData() throws Exception {
        sampleRequests();
        login("employee"); var own = dashboard.get();
        assertNull(own.global()); assertNull(own.managerPending()); assertEquals(6, own.ownTotal());
        assertEquals(5, own.ownRecent().size()); assertTrue(own.ownRecent().stream().allMatch(r -> r.requester().equals("employee")));
        assertThrows(AccessDeniedException.class, () -> statistics.global());
        mvc.perform(get("/dashboard").with(authentication(auth("employee")))).andExpect(status().isOk())
            .andExpect(content().string(not(containsString("Resurs B")))).andExpect(content().string(not(containsString("Globalni pokazatelji"))));
        login("manager"); var manager = dashboard.get();
        assertEquals(1, manager.managerPending()); assertNull(manager.global()); assertEquals(0, manager.ownTotal());
        assertTrue(manager.subordinateRecent().stream().allMatch(r -> r.requester().equals("employee")));
        assertThrows(AccessDeniedException.class, () -> statistics.global());
        tx.executeWithoutResult(s -> users.findById(ids.get("employee")).orElseThrow().assignManager(null));
        assertTrue(dashboard.get().subordinateRecent().isEmpty()); assertEquals(0, dashboard.get().managerPending());
    }
    @Test void roleDashboardsAndReadOnlyStatisticsRoutes() throws Exception {
        sampleRequests(); auditRows();
        for (String name : List.of("admin", "security", "auditor")) {
            login(name); var view = dashboard.get(); assertNotNull(view.global()); assertEquals(8, view.global().totalRequests());
            if (name.equals("security")) assertEquals(2, view.securityPending()); else assertNull(view.securityPending());
            mvc.perform(get("/dashboard").with(authentication(auth(name)))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Globalni pokazatelji")));
            mvc.perform(get("/statistics").with(authentication(auth(name)))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Podneti zahtevi u poslednjih 30 dana")))
                .andExpect(content().string(containsString("Povučen")));
            mvc.perform(post("/statistics").with(authentication(auth(name))).with(csrf())).andExpect(status().isForbidden());
        }
        for (String name : List.of("employee", "manager"))
            mvc.perform(get("/statistics").with(authentication(auth(name)))).andExpect(status().isForbidden());
    }
    @Test void multipleRolesCombinePanelsWithoutDuplicatingGlobalData() throws Exception {
        sampleRequests();
        tx.executeWithoutResult(s -> {
            var u = users.findById(ids.get("manager")).orElseThrow();
            u.addRole(roles.findByName(RoleName.IT_SECURITY).orElseThrow()); u.addRole(roles.findByName(RoleName.AUDITOR).orElseThrow());
        });
        login("manager"); var view = dashboard.get();
        assertNotNull(view.global()); assertEquals(1, view.managerPending()); assertEquals(3, view.securityPending());
        String html = mvc.perform(get("/dashboard").with(authentication(auth("manager")))).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(1, html.split("Globalni pokazatelji", -1).length - 1);
        assertEquals(1, html.split("Poslednjih deset audit aktivnosti", -1).length - 1);
    }
    @Test void dashboardsRefreshRolesAndRejectInactiveSessions() {
        login("admin"); assertNotNull(dashboard.get().global());
        tx.executeWithoutResult(s -> users.findById(ids.get("admin")).orElseThrow().replaceRoles(Set.of()));
        assertThrows(AccessDeniedException.class, () -> dashboard.get());
        login("admin");
        assertNull(dashboard.get().global()); assertTrue(dashboard.get().roles().isEmpty());
        assertThrows(AccessDeniedException.class, () -> statistics.global());
        tx.executeWithoutResult(s -> users.findById(ids.get("admin")).orElseThrow().deactivate());
        assertThrows(AccessDeniedException.class, () -> dashboard.get());
    }
    @Test void withdrawalAppearsInSearchAndStatistics() throws Exception {
        jdbc.update("insert into resources(id,code,name,active) values (100,'DEMO_TEST','Probni resurs',true)");
        login("employee"); var form = new rs.metropolitan.iam.access.dto.RequestForm(); form.setResourceId(100L); form.setJustification("Test povlačenja");
        Long id = requests.submit(form); requests.revoke(id);
        login("auditor");
        var entries = audit.search(filter("", AuditAction.REQUEST_REVOKED, AuditSubjectType.ACCESS_REQUEST, id, null, null, 0));
        assertEquals(1, entries.getTotalElements()); assertEquals("employee", entries.getContent().getFirst().actor());
        assertEquals(1, statistics.global().count(rs.metropolitan.iam.access.model.RequestStatus.REVOKED));
        mvc.perform(get("/audit").param("action","REQUEST_REVOKED").with(authentication(auth("auditor"))))
            .andExpect(status().isOk()).andExpect(content().string(containsString("Povlačenje zahteva")));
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

    @Test void sharedLayoutRendersFormsListsEmptyStatesAndActiveNavigation() throws Exception {
        var admin = auth("admin");
        for (String path : List.of("/dashboard", "/admin/users", "/admin/users/new",
                "/admin/users/" + ids.get("employee") + "/edit", "/admin/resources", "/admin/resources/new",
                "/resources", "/requests/new", "/requests/mine", "/requests/all", "/admin/requests", "/admin/grants", "/audit", "/statistics")) {
            mvc.perform(get(path).with(authentication(admin))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Pređi na sadržaj")))
                .andExpect(content().string(containsString("/js/portal.js")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
        }
        mvc.perform(get("/admin/users").with(authentication(admin)))
            .andExpect(content().string(containsString("aria-current=\"page\"")))
            .andExpect(content().string(containsString("data-confirm=")));
        mvc.perform(get("/dashboard").with(authentication(auth("employee"))))
            .andExpect(content().string(not(containsString("href=\"/admin/users\""))))
            .andExpect(content().string(not(containsString("href=\"/audit\""))));
        mvc.perform(get("/manager/requests").with(authentication(auth("manager"))))
            .andExpect(status().isOk()).andExpect(content().string(containsString("aria-current=\"page\"")));
    }

    @Test void localAssetsAndWorkflowStatusComponentsRender() throws Exception {
        for (String path : List.of("/css/portal.css", "/js/portal.js", "/favicon.svg"))
            mvc.perform(get(path).with(anonymous())).andExpect(status().isOk());
        sampleRequests();
        mvc.perform(get("/requests/100").with(authentication(auth("employee"))))
            .andExpect(status().isOk()).andExpect(content().string(containsString("data-confirm=")))
            .andExpect(content().string(containsString("status-SUBMITTED")));
        mvc.perform(get("/requests/101").with(authentication(auth("admin"))))
            .andExpect(status().isOk()).andExpect(content().string(containsString("data-confirm=")));
        mvc.perform(get("/requests/100").with(authentication(auth("manager"))))
            .andExpect(status().isOk()).andExpect(content().string(containsString("data-confirm=")));
        mvc.perform(get("/admin/resources/100/edit").with(authentication(auth("admin"))))
            .andExpect(status().isOk());
    }
}
