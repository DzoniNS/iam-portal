package rs.metropolitan.iam.management;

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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import rs.metropolitan.iam.audit.model.*;
import rs.metropolitan.iam.audit.service.AuditService;
import rs.metropolitan.iam.common.BusinessException;
import rs.metropolitan.iam.identity.dto.*;
import rs.metropolitan.iam.identity.model.*;
import rs.metropolitan.iam.identity.repository.*;
import rs.metropolitan.iam.identity.service.UserService;
import rs.metropolitan.iam.security.DatabaseUserDetailsService;
import static org.junit.jupiter.api.Assertions.*;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class AdministrationIntegrationTest extends rs.metropolitan.iam.IsolatedPostgresTest {
    @Autowired UserService service;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired DatabaseUserDetailsService details;
    @Autowired PasswordEncoder encoder;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;
    @Autowired MockMvc mvc;
    @MockitoSpyBean AuditService audit;
    @Autowired rs.metropolitan.iam.resource.service.ResourceService resourceService;
    @Autowired rs.metropolitan.iam.resource.repository.ITResourceRepository resources;
    @Autowired rs.metropolitan.iam.access.repository.AccessRequestRepository requests;
    Map<RoleName, Long> roleIds;
    Long adminId;
    Long secondAdminId;
    Long employeeId;
    String password;

    @BeforeEach
    void setup() {
        clean();
        password = UUID.randomUUID().toString();
        roleIds = new EnumMap<>(RoleName.class);
        tx.executeWithoutResult(status -> {
            for (RoleName name : RoleName.values()) roleIds.put(name, roles.save(new Role(name)).getId());
            adminId = seed("admin-fixture", RoleName.IAM_ADMIN);
            secondAdminId = seed("other-admin", RoleName.IAM_ADMIN);
            employeeId = seed("employee-fixture", RoleName.EMPLOYEE);
        });
        login("admin-fixture");
    }

    @AfterEach
    void after() { SecurityContextHolder.clearContext(); clean(); }

    private void clean() {
        if (!"iam_test".equals(jdbc.queryForObject("select current_database()", String.class))) {
            throw new IllegalStateException("Refusing to clean a non-test database");
        }
        jdbc.execute("truncate audit_logs, access_grants, access_requests, user_roles, resources, roles, users restart identity cascade");
    }

    private Long seed(String name, RoleName role) {
        User user = new User(name, name + "@example.test", "Synthetic " + name);
        user.addRole(roles.findById(roleIds.get(role)).orElseThrow());
        user.changePasswordHash(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(4).encode(password));
        return users.save(user).getId();
    }

    private Authentication auth(String username) {
        var principal = details.loadUserByUsername(username);
        return new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    }

    private void login(String username) {
        SecurityContextHolder.getContext().setAuthentication(auth(username));
    }

    private UserForm form(Long id) {
        UserView user = service.get(id);
        UserForm form = new UserForm();
        form.setUsername(user.username()); form.setEmail(user.email()); form.setFullName(user.fullName());
        form.setRoleIds(user.roleIds()); form.setManagerId(user.managerId());
        return form;
    }

    private UserForm fresh(String username) {
        UserForm form = new UserForm();
        form.setUsername(username); form.setEmail(username + "@example.test"); form.setFullName("Synthetic user");
        form.setRoleIds(Set.of(roleIds.get(RoleName.EMPLOYEE)));
        return form;
    }

    @Test void searchTreatsSqlPayloadAsDataAndTemplatesEscapeStoredHtml() throws Exception {
        String payload = "<script>alert('xss')</script>";
        var form = fresh("escaped-user"); form.setFullName(payload);
        service.create(form, password);
        assertEquals(0, service.search("' OR 1=1 --", null, null, 0).getTotalElements());
        mvc.perform(get("/admin/users").with(authentication(auth("admin-fixture"))))
            .andExpect(status().isOk()).andExpect(content().string(not(containsString(payload))))
            .andExpect(content().string(containsString("&lt;script&gt;")));
        var resource = resourceForm("escaped-resource"); resource.setDescription(payload);
        login("admin-fixture");
        resourceService.create(resource);
        mvc.perform(get("/resources").with(authentication(auth("employee-fixture"))))
            .andExpect(status().isOk()).andExpect(content().string(not(containsString(payload))))
            .andExpect(content().string(containsString("&lt;script&gt;")));
    }

    @Test void oversizedAndNegativePagesFailWithoutDatabaseDetails() throws Exception {
        for (String path : List.of("/admin/users", "/admin/resources", "/resources", "/requests/mine", "/admin/grants")) {
            for (String page : List.of("-1", "2147483647")) {
                mvc.perform(get(path).param("page", page).with(authentication(auth("admin-fixture"))))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().string(not(containsString("SQLException"))));
            }
        }
    }

    @Test void failedPasswordAuditRollsBackHashAndSecurityVersion() {
        String hash = jdbc.queryForObject("select password_hash from users where id=?", String.class, employeeId);
        Long version = jdbc.queryForObject("select security_version from users where id=?", Long.class, employeeId);
        tx.executeWithoutResult(s -> doThrow(new IllegalStateException("Synthetic failure")).when(audit)
            .record(any(), eq(AuditAction.PASSWORD_RESET), eq(AuditSubjectType.USER), eq(employeeId)));
        assertThrows(IllegalStateException.class, () -> service.resetPassword(employeeId, UUID.randomUUID().toString()));
        assertEquals(hash, jdbc.queryForObject("select password_hash from users where id=?", String.class, employeeId));
        assertEquals(version, jdbc.queryForObject("select security_version from users where id=?", Long.class, employeeId));
        assertEquals(0, jdbc.queryForObject("select count(*) from audit_logs where action='PASSWORD_RESET'", Integer.class));
    }

    @Test void resourceMutationWaitingForUserLockRejectsRevokedAdministrator() throws Exception {
        Authentication old = auth("other-admin");
        try (var pool = Executors.newSingleThreadExecutor()) {
            Future<Boolean> attempt = tx.execute(status -> {
                jdbc.execute("select pg_advisory_xact_lock(201, 1)");
                Future<Boolean> result = pool.submit(() -> {
                    SecurityContextHolder.getContext().setAuthentication(old);
                    try { resourceService.create(resourceForm("revoked-admin")); return true; }
                    catch (AccessDeniedException expected) { return false; }
                    finally { SecurityContextHolder.clearContext(); }
                });
                boolean waiting = false;
                for (int i = 0; i < 100; i++) {
                    waiting = Boolean.TRUE.equals(jdbc.queryForObject(
                        "select exists(select 1 from pg_stat_activity where datname='iam_test' " +
                        "and wait_event='advisory' and query like '%pg_advisory_xact_lock(201, 1)%')", Boolean.class));
                    if (waiting || result.isDone()) break;
                    try { Thread.sleep(50); }
                    catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
                }
                assertTrue(waiting, "Resource mutation must wait for the user-state lock");
                users.findById(secondAdminId).orElseThrow().replaceRoles(Set.of());
                return result;
            });
            assertNotNull(attempt); assertFalse(attempt.get(10, TimeUnit.SECONDS));
        }
        assertEquals(0, jdbc.queryForObject("select count(*) from resources", Integer.class));
        assertEquals(0, jdbc.queryForObject("select count(*) from audit_logs", Integer.class));
    }

    @Test
    void createSearchFilterAndAudit() {
        Long id = service.create(fresh("new-user"), password);
        assertEquals(id, service.search("new-user", AccountStatus.ACTIVE, roleIds.get(RoleName.EMPLOYEE), 0)
            .getContent().getFirst().id());
        assertTrue(service.search("new-user", AccountStatus.INACTIVE, null, 0).isEmpty());
        assertEquals(1, jdbc.queryForObject("select count(*) from audit_logs where action='USER_CREATED' and subject_id=?", Integer.class, id));
        String hash = jdbc.queryForObject("select password_hash from users where id=?", String.class, id);
        assertTrue(encoder.matches(password, hash));
        assertTrue(jdbc.queryForList("select coalesce(details,'') from audit_logs", String.class).stream()
            .noneMatch(value -> value.contains(password) || value.contains(hash)));
    }

    @Test
    void validatesUniqueFieldsRolesAndRequiredFieldsAtServiceLevel() {
        assertThrows(BusinessException.class, () -> service.create(fresh("admin-fixture"), password));
        UserForm duplicateEmail = fresh("different");
        duplicateEmail.setEmail("admin-fixture@example.test");
        assertThrows(BusinessException.class, () -> service.create(duplicateEmail, password));
        UserForm invalid = fresh("required"); invalid.setFullName(" ");
        assertThrows(BusinessException.class, () -> service.create(invalid, password));
        UserForm missingRole = fresh("missing-role"); missingRole.setRoleIds(Set.of(-1L));
        assertThrows(BusinessException.class, () -> service.create(missingRole, password));
        assertThrows(BusinessException.class, () -> service.create(fresh("weak-password"), "short"));
        assertEquals(3, jdbc.queryForObject("select count(*) from users", Integer.class));
    }

    @Test
    void rolesManagerAndStatusChangesAreAudited() {
        UserForm form = form(employeeId);
        form.setRoleIds(Set.of(roleIds.get(RoleName.AUDITOR))); form.setManagerId(adminId);
        service.update(employeeId, form);
        service.setActive(employeeId, false);
        service.setActive(employeeId, true);
        UserView result = service.get(employeeId);
        assertEquals(List.of("AUDITOR"), result.roles());
        assertEquals(adminId, result.managerId());
        var actions = jdbc.queryForList("select action from audit_logs where subject_id=?", String.class, employeeId);
        assertTrue(actions.containsAll(List.of("USER_UPDATED", "ROLE_ASSIGNED", "ROLE_REMOVED",
            "MANAGER_ASSIGNED", "USER_DEACTIVATED", "USER_ACTIVATED")));
    }

    @Test
    void forbidsSelfDeactivationRoleRemovalAndLastAdminLoss() {
        assertThrows(BusinessException.class, () -> service.setActive(adminId, false));
        UserForm self = form(adminId); self.setRoleIds(Set.of());
        assertThrows(BusinessException.class, () -> service.update(adminId, self));
        service.setActive(secondAdminId, false);
        assertThrows(BusinessException.class, () -> service.setActive(adminId, false));
        assertThrows(BusinessException.class, () -> service.update(adminId, self));
    }

    @Test
    void rejectsSelfManagementAndLongerCycle() {
        UserForm a = form(adminId); a.setManagerId(adminId);
        assertThrows(BusinessException.class, () -> service.update(adminId, a));
        a.setManagerId(secondAdminId); service.update(adminId, a);
        UserForm b = form(secondAdminId); b.setManagerId(employeeId); service.update(secondAdminId, b);
        UserForm c = form(employeeId); c.setManagerId(adminId);
        assertThrows(BusinessException.class, () -> service.update(employeeId, c));
        assertNull(service.get(employeeId).managerId());
    }

    @Test
    void passwordResetIsBcryptAndAuditDoesNotContainSecret() {
        String replacement = UUID.randomUUID().toString();
        service.resetPassword(employeeId, replacement);
        String hash = jdbc.queryForObject("select password_hash from users where id=?", String.class, employeeId);
        assertTrue(encoder.matches(replacement, hash));
        assertFalse(encoder.matches(password, hash));
        assertEquals(1, jdbc.queryForObject("select count(*) from audit_logs where action='PASSWORD_RESET'", Integer.class));
        assertTrue(jdbc.queryForList("select coalesce(details,'') from audit_logs", String.class).stream()
            .noneMatch(value -> value.contains(replacement) || value.contains(hash)));
    }

    @Test
    void auditFailureRollsBackBusinessChange() {
        UserForm form = form(employeeId); form.setFullName("Changed");
        AuditService auditTarget = org.springframework.test.util.AopTestUtils.getUltimateTargetObject(audit);
        doThrow(new IllegalStateException("Synthetic audit failure")).when(auditTarget)
            .record(any(User.class), eq(AuditAction.USER_UPDATED), eq(AuditSubjectType.USER), eq(employeeId));
        assertThrows(IllegalStateException.class, () -> service.update(employeeId, form));
        assertEquals("Synthetic employee-fixture", jdbc.queryForObject("select full_name from users where id=?", String.class, employeeId));
        assertEquals(0, jdbc.queryForObject("select count(*) from audit_logs", Integer.class));
    }

    @Test
    void serviceRejectsNonAdminAndStaleAdminSession() {
        login("employee-fixture");
        assertThrows(AccessDeniedException.class, () -> service.search("", null, null, 0));
        assertThrows(AccessDeniedException.class, () -> service.resetPassword(adminId, password));
        Authentication oldSession = auth("other-admin");
        login("admin-fixture");
        UserForm other = form(secondAdminId); other.setRoleIds(Set.of());
        service.update(secondAdminId, other);
        SecurityContextHolder.getContext().setAuthentication(oldSession);
        assertThrows(AccessDeniedException.class, () -> service.setActive(employeeId, false));
    }

    @Test
    void simultaneousAdminRemovalsPreserveAnActiveAdministrator() throws Exception {
        UserForm first = form(adminId); first.setRoleIds(Set.of());
        UserForm second = form(secondAdminId); second.setRoleIds(Set.of());
        Authentication a = auth("admin-fixture"), b = auth("other-admin");
        var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Future<Boolean> one = pool.submit(() -> concurrentUpdate(a, secondAdminId, second, barrier));
            Future<Boolean> two = pool.submit(() -> concurrentUpdate(b, adminId, first, barrier));
            assertNotEquals(one.get(15, TimeUnit.SECONDS), two.get(15, TimeUnit.SECONDS));
        }
        assertEquals(1, jdbc.queryForObject("select count(*) from users u join user_roles ur on ur.user_id=u.id join roles r on r.id=ur.role_id where u.status='ACTIVE' and r.name='IAM_ADMIN'", Integer.class));
    }

    @Test
    void simultaneousHierarchyUpdatesCannotCreateCycle() throws Exception {
        UserForm a = form(secondAdminId); a.setManagerId(employeeId);
        UserForm b = form(employeeId); b.setManagerId(secondAdminId);
        Authentication actor = auth("admin-fixture");
        var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Future<Boolean> one = pool.submit(() -> concurrentUpdate(actor, secondAdminId, a, barrier));
            Future<Boolean> two = pool.submit(() -> concurrentUpdate(actor, employeeId, b, barrier));
            assertNotEquals(one.get(15, TimeUnit.SECONDS), two.get(15, TimeUnit.SECONDS));
        }
    }

    private boolean concurrentUpdate(Authentication actor, Long id, UserForm form, CyclicBarrier barrier) throws Exception {
        try {
            SecurityContextHolder.getContext().setAuthentication(actor);
            barrier.await(5, TimeUnit.SECONDS);
            service.update(id, form); return true;
        } catch (BusinessException | AccessDeniedException expected) {
            return false;
        } finally { SecurityContextHolder.clearContext(); }
    }

    @Test
    void realPagesRenderAndNeverExposeHashes() throws Exception {
        Authentication actor = auth("admin-fixture");
        String hash = jdbc.queryForObject("select password_hash from users where id=?", String.class, employeeId);
        mvc.perform(get("/admin/users").with(authentication(actor))).andExpect(status().isOk())
            .andExpect(content().string(containsString("employee-fixture")))
            .andExpect(content().string(not(containsString(hash))));
        mvc.perform(get("/admin/users/new").with(authentication(actor))).andExpect(status().isOk());
        mvc.perform(get("/admin/users/" + employeeId + "/edit").with(authentication(actor)))
            .andExpect(status().isOk()).andExpect(content().string(not(containsString(hash))));
    }

    @Test
    void httpValidationAuthorizationCsrfAndNoPhysicalDelete() throws Exception {
        Authentication actor = auth("admin-fixture");
        mvc.perform(post("/admin/users").with(authentication(actor)).with(csrf())
                .param("username", "").param("email", "invalid").param("fullName", ""))
            .andExpect(status().isOk()).andExpect(model().attributeHasErrors("form"));
        mvc.perform(post("/admin/users/" + employeeId + "/deactivate").with(authentication(actor)))
            .andExpect(status().isForbidden());
        mvc.perform(post("/admin/users/" + employeeId + "/deactivate")
                .with(authentication(auth("employee-fixture"))).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(delete("/admin/users/" + employeeId).with(authentication(actor)).with(csrf()))
            .andExpect(status().isMethodNotAllowed());
        assertEquals(3, jdbc.queryForObject("select count(*) from users", Integer.class));
    }

    @Test
    void httpCreatesAndUpdatesUserWithoutCredentialBinding() throws Exception {
        Authentication actor = auth("admin-fixture");
        mvc.perform(post("/admin/users").with(authentication(actor)).with(csrf())
                .param("username", "web-user").param("email", "web@example.test")
                .param("fullName", "Web User").param("password", password)
                .param("roleIds", roleIds.get(RoleName.EMPLOYEE).toString()))
            .andExpect(redirectedUrl("/admin/users"));
        Long id = jdbc.queryForObject("select id from users where username='web-user'", Long.class);
        String hash = jdbc.queryForObject("select password_hash from users where id=?", String.class, id);
        mvc.perform(post("/admin/users/" + id).with(authentication(actor)).with(csrf())
                .param("username", "web-user").param("email", "web@example.test").param("fullName", "Edited")
                .param("status", "INACTIVE").param("passwordHash", "untrusted"))
            .andExpect(redirectedUrl("/admin/users"));
        assertEquals(hash, jdbc.queryForObject("select password_hash from users where id=?", String.class, id));
        assertEquals("ACTIVE", jdbc.queryForObject("select status from users where id=?", String.class, id));
    }

    private rs.metropolitan.iam.resource.dto.ResourceForm resourceForm(String code) {
        var form = new rs.metropolitan.iam.resource.dto.ResourceForm();
        form.setCode(code); form.setName("Synthetic " + code); form.setDescription("Synthetic catalog entry");
        return form;
    }

    @Test
    void resourceChangesAreAuditedAndPreserveHistoricalRequests() {
        Long id = resourceService.create(resourceForm("history"));
        tx.executeWithoutResult(status -> requests.save(new rs.metropolitan.iam.access.model.AccessRequest(
            users.findById(employeeId).orElseThrow(), resources.findById(id).orElseThrow(), "Synthetic reason")));
        var changed = resourceForm("history"); changed.setName("Updated resource");
        resourceService.update(id, changed);
        resourceService.setActive(id, false);
        assertEquals(1, resourceService.searchAdmin("", false, 0).getTotalElements());
        assertEquals(1, jdbc.queryForObject("select count(*) from access_requests where resource_id=?", Integer.class, id));
        login("employee-fixture");
        assertTrue(resourceService.active("", 0).isEmpty());
        login("admin-fixture");
        resourceService.setActive(id, true);
        assertEquals("Updated resource", resourceService.active("HISTORY", 0).getContent().getFirst().name());
        assertTrue(jdbc.queryForList("select action from audit_logs where subject_type='RESOURCE'", String.class)
            .containsAll(List.of("RESOURCE_CREATED", "RESOURCE_UPDATED", "RESOURCE_DEACTIVATED", "RESOURCE_ACTIVATED")));
    }

    @Test
    void resourceServiceValidatesFieldsUniquenessAndPhysicalDeletion() {
        Long id = resourceService.create(resourceForm("unique"));
        assertThrows(BusinessException.class, () -> resourceService.create(resourceForm("UNIQUE")));
        var invalid = resourceForm("other"); invalid.setName(" ");
        assertThrows(BusinessException.class, () -> resourceService.create(invalid));
        assertThrows(IllegalStateException.class, () -> tx.executeWithoutResult(status -> {
            var entityManager = org.springframework.orm.jpa.EntityManagerFactoryUtils.getTransactionalEntityManager(
                jdbcEntityManagerFactory());
            entityManager.remove(resources.findById(id).orElseThrow());
        }));
    }

    @Autowired jakarta.persistence.EntityManagerFactory entityManagerFactory;
    private jakarta.persistence.EntityManagerFactory jdbcEntityManagerFactory() { return entityManagerFactory; }

    @Test
    void resourceAuditFailureRollsBackChange() {
        Long id = resourceService.create(resourceForm("rollback"));
        AuditService target = org.springframework.test.util.AopTestUtils.getUltimateTargetObject(audit);
        doThrow(new IllegalStateException("Synthetic audit failure")).when(target)
            .record(any(User.class), eq(AuditAction.RESOURCE_UPDATED), eq(AuditSubjectType.RESOURCE), eq(id));
        var changed = resourceForm("rollback"); changed.setName("Must not persist");
        assertThrows(IllegalStateException.class, () -> resourceService.update(id, changed));
        assertEquals("Synthetic rollback", jdbc.queryForObject("select name from resources where id=?", String.class, id));
        assertEquals(0, jdbc.queryForObject("select count(*) from audit_logs where action='RESOURCE_UPDATED'", Integer.class));
    }

    @Test
    void allNonAdminRolesCanReadActiveCatalogButCannotModify() throws Exception {
        Long id = resourceService.create(resourceForm("visible"));
        for (RoleName role : new RoleName[]{RoleName.EMPLOYEE, RoleName.MANAGER, RoleName.IT_SECURITY, RoleName.AUDITOR}) {
            String name = "role-" + role.name().toLowerCase(Locale.ROOT);
            tx.executeWithoutResult(status -> seed(name, role));
            login(name);
            assertEquals(1, resourceService.active("", 0).getTotalElements());
            assertThrows(AccessDeniedException.class, () -> resourceService.create(resourceForm("forbidden")));
            assertThrows(AccessDeniedException.class, () -> resourceService.update(id, resourceForm("forbidden")));
            assertThrows(AccessDeniedException.class, () -> resourceService.setActive(id, false));
            assertThrows(AccessDeniedException.class, () -> resourceService.searchAdmin("", null, 0));
            assertThrows(AccessDeniedException.class, () -> service.search("", null, null, 0));
            mvc.perform(get("/resources").with(authentication(auth(name)))).andExpect(status().isOk());
            mvc.perform(post("/admin/resources/" + id + "/deactivate").with(authentication(auth(name))).with(csrf()))
                .andExpect(status().isForbidden());
        }
    }

    @Test
    void inactiveSessionCannotUseCatalog() throws Exception {
        Authentication old = auth("employee-fixture");
        service.setActive(employeeId, false);
        SecurityContextHolder.getContext().setAuthentication(old);
        assertThrows(AccessDeniedException.class, () -> resourceService.active("", 0));
        mvc.perform(get("/resources").with(authentication(old))).andExpect(redirectedUrl("/login?expired"));
    }

    @Test
    void resourcePagesValidationCsrfAndUpdatesWork() throws Exception {
        Authentication actor = auth("admin-fixture");
        mvc.perform(get("/admin/resources/new").with(authentication(actor))).andExpect(status().isOk());
        mvc.perform(post("/admin/resources").with(authentication(actor)).with(csrf())
                .param("code", "").param("name", ""))
            .andExpect(status().isOk()).andExpect(model().attributeHasErrors("form"));
        mvc.perform(post("/admin/resources").with(authentication(actor)).with(csrf())
                .param("code", "web-resource").param("name", "Web resource").param("description", "Synthetic"))
            .andExpect(redirectedUrl("/admin/resources"));
        Long id = jdbc.queryForObject("select id from resources where code='WEB-RESOURCE'", Long.class);
        mvc.perform(get("/admin/resources").with(authentication(actor))).andExpect(status().isOk());
        mvc.perform(get("/admin/resources/" + id + "/edit").with(authentication(actor))).andExpect(status().isOk());
        mvc.perform(post("/admin/resources/" + id).with(authentication(actor)).with(csrf())
                .param("code", "web-resource").param("name", "Updated").param("active", "false"))
            .andExpect(redirectedUrl("/admin/resources"));
        assertTrue(jdbc.queryForObject("select active from resources where id=?", Boolean.class, id));
        mvc.perform(post("/admin/resources/" + id + "/deactivate").with(authentication(actor)))
            .andExpect(status().isForbidden());
        mvc.perform(post("/admin/resources/" + id + "/deactivate").with(authentication(actor)).with(csrf()))
            .andExpect(redirectedUrl("/admin/resources"));
        mvc.perform(get("/resources").param("active", "false").with(authentication(auth("employee-fixture"))))
            .andExpect(status().isOk()).andExpect(content().string(not(containsString("WEB-RESOURCE"))));
        mvc.perform(delete("/admin/resources/" + id).with(authentication(actor)).with(csrf()))
            .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void dashboardShowsOnlyRoleAppropriateNavigation() throws Exception {
        mvc.perform(get("/dashboard").with(authentication(auth("admin-fixture"))))
            .andExpect(status().isOk()).andExpect(content().string(containsString("/admin/users")))
            .andExpect(content().string(containsString("/admin/resources")));
        mvc.perform(get("/dashboard").with(authentication(auth("employee-fixture"))))
            .andExpect(status().isOk()).andExpect(content().string(containsString("/resources")))
            .andExpect(content().string(not(containsString("/admin/users"))));
    }

    @Test
    void rolesStatusesAndValidationUseSerbianLatinEvenWithEnglishBrowser() throws Exception {
        Authentication actor = auth("admin-fixture");
        mvc.perform(get("/admin/users").with(authentication(actor)).header("Accept-Language", "en"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("IAM administrator")))
            .andExpect(content().string(containsString("Zaposleni")))
            .andExpect(content().string(containsString("Rukovodilac")))
            .andExpect(content().string(containsString("IT bezbednost")))
            .andExpect(content().string(containsString("Revizor")))
            .andExpect(content().string(containsString(">Aktivan<")))
            .andExpect(content().string(not(containsString(">ACTIVE<"))))
            .andExpect(content().string(not(containsString(">IAM_ADMIN<"))));
        mvc.perform(post("/admin/users").with(authentication(actor)).with(csrf())
                .header("Accept-Language", "en").param("username", "")
                .param("email", "invalid").param("fullName", ""))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("Polje je obavezno.")))
            .andExpect(content().string(containsString("Unesite ispravnu adresu elektronske pošte.")))
            .andExpect(content().string(not(containsString("must not be blank"))));
    }

    @Test
    void genericErrorPageUsesSerbianAndDoesNotExposeTechnicalMessage() throws Exception {
        mvc.perform(get("/error").accept("text/html").with(request -> {
                request.setDispatcherType(jakarta.servlet.DispatcherType.ERROR);
                request.setAttribute(jakarta.servlet.RequestDispatcher.ERROR_STATUS_CODE, 404);
                request.setAttribute(jakarta.servlet.RequestDispatcher.ERROR_MESSAGE, "Internal technical message");
                return request;
            }))
            .andExpect(status().isNotFound())
            .andExpect(content().string(containsString("Tražena stranica ne postoji.")))
            .andExpect(content().string(not(containsString("Internal technical message"))));
    }
}
