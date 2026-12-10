package rs.metropolitan.iam.audit.dto;

import java.time.Instant;
import rs.metropolitan.iam.audit.model.*;
import rs.metropolitan.iam.identity.model.RoleName;

public record AuditView(Long id, Instant occurredAt, String actor, AuditAction action,
                        AuditSubjectType subjectType, Long subjectId, RoleName detailRole) {
    public static AuditView from(AuditLog log) {
        // Only known structured values may leave the audit boundary. Never expose arbitrary details.
        RoleName role = null;
        if (log.getDetails() != null && (log.getAction() == AuditAction.ROLE_ASSIGNED
                || log.getAction() == AuditAction.ROLE_REMOVED)) {
            for (RoleName candidate : RoleName.values())
                if (log.getDetails().equals("role=" + candidate.name())) role = candidate;
        }
        return new AuditView(log.getId(), log.getOccurredAt(), log.getActor().getUsername(),
            log.getAction(), log.getSubjectType(), log.getSubjectId(), role);
    }
}
