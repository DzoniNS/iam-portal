package rs.metropolitan.iam.audit.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import rs.metropolitan.iam.audit.model.*;
import rs.metropolitan.iam.audit.repository.AuditLogRepository;
import rs.metropolitan.iam.identity.model.*;
import rs.metropolitan.iam.security.authorization.CanAdminister;

@Service
@CanAdminister
@Transactional(propagation = Propagation.MANDATORY)
public class AuditService {
    private final AuditLogRepository logs;
    public AuditService(AuditLogRepository logs) { this.logs = logs; }

    public void record(User actor, AuditAction action, AuditSubjectType subjectType, Long subjectId) {
        logs.save(new AuditLog(actor, action, subjectType, subjectId, null));
    }

    public void role(User actor, AuditAction action, Long userId, RoleName role) {
        // Only an enum can enter details, never arbitrary form input or a password.
        logs.save(new AuditLog(actor, action, AuditSubjectType.USER, userId, "role=" + role.name()));
    }
}
