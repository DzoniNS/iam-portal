package rs.metropolitan.iam;

import jakarta.persistence.EntityManager;
import jakarta.persistence.OptimisticLockException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import rs.metropolitan.iam.access.model.*;
import rs.metropolitan.iam.access.repository.*;
import rs.metropolitan.iam.audit.model.*;
import rs.metropolitan.iam.audit.repository.AuditLogRepository;
import rs.metropolitan.iam.identity.model.*;
import rs.metropolitan.iam.identity.repository.*;
import rs.metropolitan.iam.resource.model.ITResource;
import rs.metropolitan.iam.resource.repository.ITResourceRepository;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

// Isolated PostgreSQL on loopback port 55432. Every test rolls back its data.
@org.springframework.test.context.ActiveProfiles("test")
@SpringBootTest
@Transactional
class DataModelIntegrationTest extends rs.metropolitan.iam.IsolatedPostgresTest {
    @Autowired EntityManager entityManager;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired ITResourceRepository resources;
    @Autowired AccessRequestRepository requests;
    @Autowired AccessGrantRepository grants;
    @Autowired AuditLogRepository audits;

    private User user() {
        String suffix = UUID.randomUUID().toString();
        return users.save(new User("test-" + suffix, suffix + "@example.test", "Synthetic Test User"));
    }

    private ITResource resource() {
        return resources.save(new ITResource(UUID.randomUUID().toString(), "Synthetic resource", "Integration test"));
    }

    private AccessRequest request() {
        return requests.save(new AccessRequest(user(), resource(), "Synthetic test justification"));
    }

    private Role role(RoleName name) {
        return roles.findByName(name).orElseGet(() -> roles.save(new Role(name)));
    }

    @Test
    void createsExactlySevenTablesInPublicSchema() {
        Set<String> expected = Set.of("users", "roles", "user_roles", "resources",
            "access_requests", "access_grants", "audit_logs");
        assertEquals(expected, Set.copyOf(jdbc.queryForList(
            "select tablename from pg_tables where schemaname = 'public'", String.class)));
        assertEquals(7, jdbc.queryForObject(
            "select count(*) from pg_constraint where connamespace = 'public'::regnamespace and contype = 'p'",
            Integer.class));
        assertEquals("PostgreSQL", jdbc.execute((java.sql.Connection connection) ->
            connection.getMetaData().getDatabaseProductName()));
    }

    @Test
    void persistsMultipleRolesManagerAndMultipleRequests() {
        User manager = user();
        User employee = user();
        employee.assignManager(manager);
        employee.addRole(role(RoleName.EMPLOYEE));
        employee.addRole(role(RoleName.AUDITOR));
        employee.addRole(role(RoleName.AUDITOR));
        ITResource resource = resource();
        requests.save(new AccessRequest(employee, resource, "First synthetic reason"));
        requests.save(new AccessRequest(employee, resource, "Second synthetic reason"));
        entityManager.flush();
        entityManager.clear();

        User loaded = users.findByUsername(employee.getUsername()).orElseThrow();
        assertEquals(manager.getId(), loaded.getManager().getId());
        assertEquals(2, loaded.getRoles().size());
        assertEquals(2, requests.findByRequesterId(employee.getId()).size());
        assertEquals(1, users.findByManagerId(manager.getId()).size());
        assertEquals(resource.getId(), resources.findByCode(resource.getCode()).orElseThrow().getId());
    }

    @Test
    void persistsCompletedGrantAndAuditHistory() {
        AccessRequest request = request();
        User actor = user();
        request.approve(actor);
        AccessGrant grant = grants.save(new AccessGrant(request, actor));
        AuditLog audit = audits.save(new AuditLog(actor, AuditAction.ACCESS_GRANTED,
            AuditSubjectType.ACCESS_GRANT, grant.getId(), "Synthetic grant"));
        entityManager.flush();
        entityManager.clear();

        AccessRequest loaded = requests.findById(request.getId()).orElseThrow();
        assertEquals(RequestStatus.COMPLETED, loaded.getStatus());
        assertEquals(actor.getId(), loaded.getDecidedBy().getId());
        assertNotNull(loaded.getDecidedAt());
        AccessGrant loadedGrant = grants.findByRequestId(request.getId()).orElseThrow();
        assertEquals(loaded.getRequester().getId(), loadedGrant.getRequest().getRequester().getId());
        assertEquals(loaded.getResource().getId(), loadedGrant.getRequest().getResource().getId());
        assertEquals(actor.getId(), loadedGrant.getGrantedBy().getId());
        AuditLog loadedAudit = audits.findBySubjectTypeAndSubjectIdOrderByOccurredAtAsc(
            AuditSubjectType.ACCESS_GRANT, grant.getId()).getFirst();
        assertEquals(audit.getId(), loadedAudit.getId());
        assertEquals(actor.getId(), loadedAudit.getActor().getId());
        assertEquals(AuditAction.ACCESS_GRANTED, loadedAudit.getAction());
        assertNotNull(loadedAudit.getOccurredAt());
    }

    @Test
    void deactivationPreservesRequestsAndAuditActor() {
        AccessRequest request = request();
        User employee = request.getRequester();
        AuditLog audit = audits.save(new AuditLog(employee, AuditAction.USER_DEACTIVATED,
            AuditSubjectType.USER, employee.getId(), null));
        employee.deactivate();
        entityManager.flush();
        entityManager.clear();
        assertEquals(AccountStatus.INACTIVE, users.findById(employee.getId()).orElseThrow().getStatus());
        assertEquals(employee.getId(), requests.findById(request.getId()).orElseThrow().getRequester().getId());
        assertEquals(employee.getId(), audits.findById(audit.getId()).orElseThrow().getActor().getId());
    }

    @Test
    void preventsPhysicalDeletionOfUser() {
        User user = user();
        assertThrows(IllegalStateException.class, () -> entityManager.remove(user));
    }

    @Test
    void preventsPhysicalDeletionOfAuditHistory() {
        User actor = user();
        AuditLog audit = audits.save(new AuditLog(actor, AuditAction.USER_CREATED,
            AuditSubjectType.USER, actor.getId(), null));
        assertThrows(IllegalStateException.class, () -> entityManager.remove(audit));
    }

    @Test
    void databaseRejectsDuplicateGrantForRequest() {
        AccessRequest request = request();
        User actor = user();
        request.approve(actor);
        grants.save(new AccessGrant(request, actor));
        entityManager.flush();
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
            "insert into access_grants(request_id, granted_by_id, granted_at) values (?, ?, current_timestamp)",
            request.getId(), actor.getId()));
    }

    @Test
    void databaseRejectsBlankJustification() {
        AccessRequest request = request();
        entityManager.flush();
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
            "update access_requests set justification = '   ' where id = ?", request.getId()));
    }

    @Test
    void databaseRequiresJustification() {
        AccessRequest request = request();
        entityManager.flush();
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
            "update access_requests set justification = null where id = ?", request.getId()));
    }

    @Test
    void databaseRejectsDecisionWithoutActorAndTime() {
        AccessRequest request = request();
        entityManager.flush();
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
            "update access_requests set status = 'APPROVED' where id = ?", request.getId()));
    }

    @Test
    void databaseRejectsUnknownStatus() {
        AccessRequest request = request();
        entityManager.flush();
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
            "update access_requests set status = 'UNKNOWN' where id = ?", request.getId()));
    }

    @Test
    void databaseEnforcesForeignKey() {
        AccessRequest request = request();
        entityManager.flush();
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
            "update access_requests set requester_id = -1 where id = ?", request.getId()));
    }

    @Test
    void databaseRejectsDuplicateRoleMembership() {
        User user = user();
        Role role = role(RoleName.EMPLOYEE);
        user.addRole(role);
        entityManager.flush();
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
            "insert into user_roles(user_id, role_id) values (?, ?)", user.getId(), role.getId()));
    }

    @Test
    void databaseRejectsDuplicateUsername() {
        User user = user();
        entityManager.flush();
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
            "insert into users(username, email, full_name, status) values (?, ?, 'Test', 'ACTIVE')",
            user.getUsername(), UUID.randomUUID() + "@example.test"));
    }

    @Test
    void databaseRejectsDuplicateEmail() {
        User user = user();
        entityManager.flush();
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
            "insert into users(username, email, full_name, status) values (?, ?, 'Test', 'ACTIVE')",
            UUID.randomUUID().toString(), user.getEmail()));
    }

    @Test
    void databaseRejectsSelfManagement() {
        User user = user();
        entityManager.flush();
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
            "update users set manager_id = id where id = ?", user.getId()));
    }

    @Test
    void optimisticLockRejectsStaleDecision() {
        AccessRequest request = request();
        User actor = user();
        entityManager.flush();
        jdbc.update("update access_requests set version = version + 1 where id = ?", request.getId());
        request.approve(actor);
        assertThrows(OptimisticLockException.class, () -> entityManager.flush());
    }
}
