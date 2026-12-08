package rs.metropolitan.iam.audit.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;
import rs.metropolitan.iam.audit.model.*;

// Explicit operations: no physical delete API is exposed.
public interface AuditLogRepository extends Repository<AuditLog, Long> {
    AuditLog save(AuditLog entity);
    Optional<AuditLog> findById(Long id);
    List<AuditLog> findAll();
    List<AuditLog> findBySubjectTypeAndSubjectIdOrderByOccurredAtAsc(AuditSubjectType subjectType, Long subjectId);
}
