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
    private final rs.metropolitan.iam.security.CurrentUser current;
    public AuditService(AuditLogRepository logs, rs.metropolitan.iam.security.CurrentUser current) {
        this.logs = logs; this.current = current;
    }

    @rs.metropolitan.iam.security.authorization.CanReadAll
    @Transactional(readOnly = true, propagation = Propagation.REQUIRED)
    public org.springframework.data.domain.Page<rs.metropolitan.iam.audit.dto.AuditView> search(
            rs.metropolitan.iam.audit.dto.AuditFilter filter) {
        current.reader();
        if (filter == null) throw new rs.metropolitan.iam.common.BusinessException("Filter je obavezan.");
        var from = filter.from() == null ? java.time.Instant.parse("1900-01-01T00:00:00Z")
            : filter.from().atStartOfDay(java.time.ZoneOffset.UTC).toInstant();
        var until = filter.to() == null ? java.time.Instant.parse("9999-01-01T00:00:00Z")
            : filter.to().plusDays(1).atStartOfDay(java.time.ZoneOffset.UTC).toInstant();
        return logs.search(filter.q(), filter.action(), filter.subjectType(), filter.subjectId(), from, until,
            org.springframework.data.domain.PageRequest.of(filter.page(), 20,
                org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "occurredAt", "id")))
            .map(rs.metropolitan.iam.audit.dto.AuditView::from);
    }

    @rs.metropolitan.iam.security.authorization.CanReadAll
    @Transactional(readOnly = true, propagation = Propagation.REQUIRED)
    public java.util.List<rs.metropolitan.iam.audit.dto.AuditView> latest() {
        current.reader();
        return logs.search("", null, null, null, java.time.Instant.parse("1900-01-01T00:00:00Z"),
            java.time.Instant.parse("9999-01-01T00:00:00Z"), org.springframework.data.domain.PageRequest.of(0, 10,
                org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "occurredAt", "id")))
            .map(rs.metropolitan.iam.audit.dto.AuditView::from).getContent();
    }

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
