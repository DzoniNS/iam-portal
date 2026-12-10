package rs.metropolitan.iam.access;

import java.util.*;
import java.util.concurrent.*;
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import rs.metropolitan.iam.access.dto.*;
import rs.metropolitan.iam.access.model.*;
import rs.metropolitan.iam.access.service.RequestService;
import rs.metropolitan.iam.audit.model.*;
import rs.metropolitan.iam.audit.service.AuditService;
import rs.metropolitan.iam.common.BusinessException;
import rs.metropolitan.iam.identity.model.*;
import rs.metropolitan.iam.identity.repository.*;
import rs.metropolitan.iam.resource.model.ITResource;
import rs.metropolitan.iam.resource.repository.ITResourceRepository;
import rs.metropolitan.iam.security.DatabaseUserDetailsService;
import static org.junit.jupiter.api.Assertions.*;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class WorkflowIntegrationTest extends rs.metropolitan.iam.IsolatedPostgresTest {
    @Autowired RequestService service;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired ITResourceRepository resources;
    @Autowired DatabaseUserDetailsService details;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;
    @Autowired MockMvc mvc;
    @MockitoSpyBean AuditService audit;
    Long employeeId, managerId, resourceId;

    @BeforeEach void setup() {
        clean();
        tx.executeWithoutResult(s -> {
            for (RoleName role : RoleName.values()) roles.save(new Role(role));
            User manager = seed("manager", RoleName.MANAGER);
            managerId = manager.getId();
            User employee = seed("employee", RoleName.EMPLOYEE);
            employee.assignManager(manager); employeeId = employee.getId();
            seed("other", RoleName.EMPLOYEE);
            seed("admin", RoleName.IAM_ADMIN);
            seed("security", RoleName.IT_SECURITY);
            seed("auditor", RoleName.AUDITOR);
            resourceId = resources.save(new ITResource("TEST", "Probni resurs", "Simulacija")).getId();
        });
        login("employee");
    }
    @AfterEach void after() { SecurityContextHolder.clearContext(); clean(); }
    void clean() {
        if (!"iam_test".equals(jdbc.queryForObject("select current_database()", String.class)))
            throw new IllegalStateException("Refusing non-test database");
        jdbc.execute("truncate audit_logs, access_grants, access_requests, user_roles, resources, roles, users restart identity cascade");
    }
    User seed(String name, RoleName role) {
        User u = new User(name, name + "@example.test", "Test " + name);
        u.addRole(roles.findByName(role).orElseThrow());
        u.changePasswordHash(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(4)
            .encode(UUID.randomUUID().toString()));
        return users.save(u);
    }
    Authentication auth(String name) {
        var p = details.loadUserByUsername(name);
        return new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities());
    }
    void login(String name) { SecurityContextHolder.getContext().setAuthentication(auth(name)); }
    RequestForm form() {
        var f = new RequestForm(); f.setResourceId(resourceId); f.setJustification("Pristup za fakultetsku demonstraciju."); return f;
    }
    int count(String table) { return jdbc.queryForObject("select count(*) from " + table, Integer.class); }

    @Test void managerApprovalRecordsDecisionAndAudit() {
        Long id = service.submit(form()); login("manager");
        assertEquals(1, service.subordinates("employee", RequestStatus.SUBMITTED, 0).getTotalElements());
        assertTrue(service.get(id).canDecide());
        service.decide(id, true, "Potreban pristup.");
        var result = service.get(id);
        assertEquals(RequestStatus.APPROVED, result.status());
        assertEquals("manager", result.decidedBy()); assertNotNull(result.decidedAt());
        assertEquals("Potreban pristup.", result.decisionNote());
        assertThrows(BusinessException.class, () -> service.decide(id, false, "Kasna odluka"));
        assertEquals(1, jdbc.queryForObject("select count(*) from audit_logs where action='REQUEST_APPROVED'", Integer.class));
    }
    @Test void rejectionNeedsReasonAndAllowsResubmission() {
        Long id = service.submit(form()); login("manager");
        assertThrows(BusinessException.class, () -> service.decide(id, false, "  "));
        assertThrows(BusinessException.class, () -> service.decide(id, true, "x".repeat(2001)));
        assertEquals(RequestStatus.SUBMITTED, service.get(id).status());
        service.decide(id, false, "Nije potreban za zadatak.");
        assertEquals(RequestStatus.REJECTED, service.get(id).status());
        login("employee"); assertNotEquals(id, service.submit(form()));
    }
    @Test void currentHierarchyAndCurrentRolesAreRequired() {
        Long id = service.submit(form()); login("manager");
        tx.executeWithoutResult(s -> users.findById(employeeId).orElseThrow().assignManager(null));
        assertTrue(service.subordinates("", null, 0).isEmpty());
        assertThrows(AccessDeniedException.class, () -> service.get(id));
        assertThrows(AccessDeniedException.class, () -> service.decide(id, true, ""));
        tx.executeWithoutResult(s -> {
            users.findById(employeeId).orElseThrow().assignManager(users.findById(managerId).orElseThrow());
            users.findById(managerId).orElseThrow().replaceRoles(Set.of());
        });
        assertThrows(AccessDeniedException.class, () -> service.decide(id, true, ""));
        assertThrows(AccessDeniedException.class, () -> service.subordinates("", null, 0));
    }
    @Test void securityDecidesUnrelatedRequestsButAuditorCannot() {
        Long id = service.submit(form()); login("auditor");
        assertEquals(1, service.all("employee", null, 0).getTotalElements());
        assertFalse(service.get(id).canDecide());
        assertThrows(AccessDeniedException.class, () -> service.decide(id, true, ""));
        assertThrows(AccessDeniedException.class, () -> service.revoke(id));
        login("security"); service.decide(id, false, "Bezbednosno obrazloženje.");
        assertEquals("security", service.get(id).decidedBy());
        assertEquals(RequestStatus.REJECTED, service.get(id).status());
    }
    @Test void multipleRolesNeverAllowSelfDecision() {
        tx.executeWithoutResult(s -> {
            var u = users.findById(employeeId).orElseThrow();
            u.addRole(roles.findByName(RoleName.MANAGER).orElseThrow());
            u.addRole(roles.findByName(RoleName.IT_SECURITY).orElseThrow());
            u.addRole(roles.findByName(RoleName.IAM_ADMIN).orElseThrow());
        });
        login("employee"); Long id = service.submit(form());
        assertThrows(AccessDeniedException.class, () -> service.decide(id, true, ""));
        assertThrows(AccessDeniedException.class, () -> service.decide(id, false, "Samostalno odbijanje"));
        assertFalse(service.get(id).canDecide());
    }
    @Test void withdrawalPreservesApprovalAndAllowsResubmission() {
        Long id = service.submit(form()); login("manager"); service.decide(id, true, "Odobrenje");
        assertThrows(AccessDeniedException.class, () -> service.revoke(id));
        login("employee"); service.revoke(id);
        assertEquals(RequestStatus.REVOKED, service.get(id).status());
        assertEquals("manager", service.get(id).decidedBy()); assertNotNull(service.get(id).revokedAt());
        assertThrows(BusinessException.class, () -> service.revoke(id));
        assertNotEquals(id, service.submit(form()));
        assertEquals(1, jdbc.queryForObject("select count(*) from audit_logs where action='REQUEST_REVOKED'", Integer.class));
    }
    @Test void decisionRollsBackWithAuditFailure() {
        Long id = service.submit(form()); login("manager");
        AuditService target = org.springframework.test.util.AopTestUtils.getUltimateTargetObject(audit);
        doThrow(new IllegalStateException("Synthetic audit failure")).when(target).request(any(), eq(AuditAction.REQUEST_APPROVED), eq(id));
        assertThrows(IllegalStateException.class, () -> service.decide(id, true, ""));
        assertEquals(RequestStatus.SUBMITTED, service.get(id).status());
        assertNull(service.get(id).decidedAt()); assertEquals(1, count("audit_logs"));
    }
    @Test void realDecisionRoutesAndRoleRestrictions() throws Exception {
        Long id = service.submit(form());
        mvc.perform(get("/manager/requests").with(authentication(auth("manager")))).andExpect(status().isOk());
        mvc.perform(get("/requests/all").with(authentication(auth("security")))).andExpect(status().isOk());
        mvc.perform(get("/requests/all").with(authentication(auth("employee")))).andExpect(status().isForbidden());
        mvc.perform(get("/requests/" + id).with(authentication(auth("manager"))))
            .andExpect(status().isOk()).andExpect(content().string(containsString("Odobri zahtev")));
        for (String action : List.of("approve", "reject", "revoke")) {
            mvc.perform(post("/requests/" + id + "/" + action).with(authentication(auth("security"))))
                .andExpect(status().isForbidden());
        }
        mvc.perform(post("/requests/" + id + "/approve").with(authentication(auth("auditor"))).with(csrf()))
            .andExpect(status().isForbidden());
        mvc.perform(post("/requests/" + id + "/approve").with(authentication(auth("security"))).with(csrf()))
            .andExpect(status().is3xxRedirection());
        mvc.perform(post("/requests/" + id + "/revoke").with(authentication(auth("employee"))).with(csrf()))
            .andExpect(status().is3xxRedirection());
    }

    @Test void submissionOwnershipSearchAndAudit() {
        Long id = service.submit(form());
        assertEquals(RequestStatus.SUBMITTED, service.get(id).status());
        assertEquals("employee", service.get(id).requester());
        assertEquals(1, service.mine("Probni", RequestStatus.SUBMITTED, 0).getTotalElements());
        assertTrue(service.mine("absent", null, 0).isEmpty());
        assertTrue(service.mine("", RequestStatus.APPROVED, 0).isEmpty());
        assertEquals(1, jdbc.queryForObject("select count(*) from audit_logs where actor_id=? and action='REQUEST_SUBMITTED' and subject_id=?", Integer.class, employeeId, id));
        login("other"); assertTrue(service.mine("", null, 0).isEmpty());
        assertThrows(AccessDeniedException.class, () -> service.get(id));
    }
    @Test void rejectsMissingJustificationAndInactiveResource() {
        var f = form(); f.setJustification("  ");
        assertThrows(BusinessException.class, () -> service.submit(f));
        tx.executeWithoutResult(s -> resources.findById(resourceId).orElseThrow().deactivate());
        assertThrows(BusinessException.class, () -> service.submit(form()));
        assertEquals(0, count("access_requests"));
    }
    @Test void requiresActiveManagerWithCurrentRole() {
        login("other"); assertThrows(BusinessException.class, () -> service.submit(form()));
        login("employee");
        tx.executeWithoutResult(s -> users.findById(managerId).orElseThrow().deactivate());
        assertThrows(BusinessException.class, () -> service.submit(form()));
        tx.executeWithoutResult(s -> { var m = users.findById(managerId).orElseThrow(); m.activate(); m.replaceRoles(Set.of()); });
        assertThrows(BusinessException.class, () -> service.submit(form()));
    }
    @Test void duplicateAndInactiveActorAreRejected() {
        service.submit(form());
        assertThrows(BusinessException.class, () -> service.submit(form()));
        tx.executeWithoutResult(s -> users.findById(employeeId).orElseThrow().deactivate());
        assertThrows(AccessDeniedException.class, () -> service.submit(form()));
    }
    @Test void submissionRollsBackWhenAuditFails() {
        AuditService target = org.springframework.test.util.AopTestUtils.getUltimateTargetObject(audit);
        doThrow(new IllegalStateException("Synthetic audit failure")).when(target).request(any(), eq(AuditAction.REQUEST_SUBMITTED), anyLong());
        assertThrows(IllegalStateException.class, () -> service.submit(form()));
        assertEquals(0, count("access_requests")); assertEquals(0, count("audit_logs"));
    }
    @Test void concurrentSubmissionsCreateOneRequest() throws Exception {
        assertEquals(1, concurrent("employee", () -> service.submit(form())));
        assertEquals(1, count("access_requests")); assertEquals(1, count("audit_logs"));
    }
    int concurrent(String name, Runnable action) throws Exception {
        var authentication = auth(name);
        var ready = new CountDownLatch(2); var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Callable<Boolean> work = () -> {
                SecurityContextHolder.getContext().setAuthentication(authentication);
                ready.countDown();
                try { if (!start.await(10, TimeUnit.SECONDS)) throw new AssertionError("Start timeout");
                    action.run(); return true;
                } catch (BusinessException e) { return false; }
                finally { SecurityContextHolder.clearContext(); }
            };
            var a = pool.submit(work); var b = pool.submit(work);
            assertTrue(ready.await(10, TimeUnit.SECONDS)); start.countDown();
            return (a.get(20, TimeUnit.SECONDS) ? 1 : 0) + (b.get(20, TimeUnit.SECONDS) ? 1 : 0);
        }
    }
    @Test void realPagesCsrfAndUntrustedRequesterId() throws Exception {
        var actor = auth("employee");
        mvc.perform(get("/requests/new").with(authentication(actor))).andExpect(status().isOk());
        mvc.perform(post("/requests").with(authentication(actor)).param("resourceId", resourceId.toString())
            .param("justification", "Poslovno obrazloženje")).andExpect(status().isForbidden());
        mvc.perform(post("/requests").with(authentication(actor)).with(csrf()).param("resourceId", resourceId.toString())
            .param("requesterId", managerId.toString()).param("justification", "Poslovno obrazloženje"))
            .andExpect(status().is3xxRedirection());
        Long id = jdbc.queryForObject("select id from access_requests", Long.class);
        assertEquals(employeeId, jdbc.queryForObject("select requester_id from access_requests", Long.class));
        mvc.perform(get("/requests/" + id).with(authentication(actor))).andExpect(status().isOk())
            .andExpect(content().string(containsString("Poslovno obrazloženje")));
        mvc.perform(get("/requests/mine").with(authentication(actor))).andExpect(status().isOk());
        mvc.perform(get("/requests/" + id).with(authentication(auth("other")))).andExpect(status().isForbidden());
    }
}
