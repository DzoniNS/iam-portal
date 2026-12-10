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
