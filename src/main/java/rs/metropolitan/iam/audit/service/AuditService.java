package rs.metropolitan.iam.audit.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import rs.metropolitan.iam.audit.model.*;
import rs.metropolitan.iam.audit.repository.AuditLogRepository;
import rs.metropolitan.iam.identity.model.*;
import rs.metropolitan.iam.security.authorization.CanAdminister;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class AuditService {
    private final AuditLogRepository logs;
    public AuditService(AuditLogRepository logs) { this.logs = logs; }

    @CanAdminister
    public void record(User actor, AuditAction action, AuditSubjectType subjectType, Long subjectId) {
        logs.save(new AuditLog(actor, action, subjectType, subjectId, null));
    }

    @CanAdminister
    public void role(User actor, AuditAction action, Long userId, RoleName role) {
        // Only an enum can enter details, never arbitrary form input or a password.
        logs.save(new AuditLog(actor, action, AuditSubjectType.USER, userId, "role=" + role.name()));
    }

    @org.springframework.security.access.prepost.PreAuthorize("isAuthenticated()")
    public void request(User actor, AuditAction action, Long requestId) {
        if (action != AuditAction.REQUEST_SUBMITTED && action != AuditAction.REQUEST_APPROVED
                && action != AuditAction.REQUEST_REJECTED && action != AuditAction.REQUEST_REVOKED
                && action != AuditAction.ACCESS_GRANTED) {
            throw new IllegalArgumentException("Unsupported request audit action");
        }
        logs.save(new AuditLog(actor, action, AuditSubjectType.ACCESS_REQUEST, requestId, null));
    }
}
