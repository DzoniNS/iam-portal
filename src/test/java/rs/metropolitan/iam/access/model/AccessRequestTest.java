package rs.metropolitan.iam.access.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import rs.metropolitan.iam.identity.model.User;
import rs.metropolitan.iam.resource.model.ITResource;

import static org.junit.jupiter.api.Assertions.*;

class AccessRequestTest {
    private final User employee = new User("employee", "employee@example.test", "Test Employee");
    private final User manager = new User("manager", "manager@example.test", "Test Manager");
    private final ITResource resource = new ITResource("TEST", "Test resource", null);

    private AccessRequest request() {
        return new AccessRequest(employee, resource, "Required for a test assignment");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n"})
    void requiresJustification(String justification) {
        assertThrows(IllegalArgumentException.class, () -> new AccessRequest(employee, resource, justification));
    }

    @Test
    void rejectsTooLongJustification() {
        assertThrows(IllegalArgumentException.class, () -> new AccessRequest(employee, resource, "x".repeat(2001)));
    }

    @Test
    void submittedRequestCannotBeGranted() {
        AccessRequest request = request();
        assertThrows(IllegalStateException.class, () -> new AccessGrant(request, manager));
        assertEquals(RequestStatus.SUBMITTED, request.getStatus());
    }

    @Test
    void rejectionRecordsActorAndTimeAndCannotBeGranted() {
        AccessRequest request = request();
        request.reject(manager, "Test rejection");
        assertEquals(RequestStatus.REJECTED, request.getStatus());
        assertSame(manager, request.getDecidedBy());
        assertNotNull(request.getDecidedAt());
        assertThrows(IllegalStateException.class, () -> new AccessGrant(request, manager));
        assertThrows(IllegalStateException.class, () -> request.approve(manager));
    }

    @Test
    void approvalCanBeCompletedExactlyOnce() {
        AccessRequest request = request();
        request.approve(manager);
        assertEquals(RequestStatus.APPROVED, request.getStatus());
        var decisionTime = request.getDecidedAt();
        AccessGrant grant = new AccessGrant(request, manager);
        assertEquals(RequestStatus.COMPLETED, request.getStatus());
        assertSame(request, grant.getRequest());
        assertSame(manager, request.getDecidedBy());
        assertEquals(decisionTime, request.getDecidedAt());
        assertNotNull(grant.getGrantedAt());
        assertThrows(IllegalStateException.class, () -> new AccessGrant(request, manager));
        assertThrows(IllegalStateException.class, () -> request.reject(manager, "Test rejection"));
    }

    @Test
    void nullActorDoesNotChangeRequestState() {
        AccessRequest request = request();
        assertThrows(NullPointerException.class, () -> request.approve(null));
        assertEquals(RequestStatus.SUBMITTED, request.getStatus());
        request.approve(manager);
        assertThrows(NullPointerException.class, () -> new AccessGrant(request, null));
        assertEquals(RequestStatus.APPROVED, request.getStatus());
    }

    @Test
    void userCannotBeOwnManager() {
        assertThrows(IllegalArgumentException.class, () -> employee.assignManager(employee));
    }

    @Test void rejectionRequiresReasonAndSelfDecisionIsForbidden() {
        var r = request();
        assertThrows(IllegalArgumentException.class, () -> r.reject(manager, " "));
        assertThrows(IllegalArgumentException.class, () -> r.approve(employee));
        assertEquals(RequestStatus.SUBMITTED, r.getStatus());
    }

    @Test void withdrawalPreservesHistoryAndBlocksFulfillment() {
        var r = request(); r.approve(manager); var decidedAt = r.getDecidedAt();
        r.revoke();
        assertEquals(RequestStatus.REVOKED, r.getStatus());
        assertEquals(decidedAt, r.getDecidedAt()); assertNotNull(r.getRevokedAt());
        assertThrows(IllegalStateException.class, () -> new AccessGrant(r, manager));
        assertThrows(IllegalStateException.class, r::revoke);
    }
}
