package rs.metropolitan.iam.audit.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;
import rs.metropolitan.iam.audit.model.*;

// Explicit operations: no physical delete API is exposed.
public interface AuditLogRepository extends Repository<AuditLog, Long> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "actor")
    @org.springframework.data.jpa.repository.Query("select a from AuditLog a where " +
        "(lower(a.actor.username) like lower(concat('%', :q, '%')) or " +
        "lower(a.actor.fullName) like lower(concat('%', :q, '%')) or cast(a.subjectId as string) like concat('%', :q, '%')) " +
        "and (:action is null or a.action = :action) and (:type is null or a.subjectType = :type) " +
        "and (:subjectId is null or a.subjectId = :subjectId) and a.occurredAt >= :from and a.occurredAt < :until")
    org.springframework.data.domain.Page<AuditLog> search(String q, AuditAction action, AuditSubjectType type,
        Long subjectId, java.time.Instant from, java.time.Instant until, org.springframework.data.domain.Pageable pageable);
    AuditLog save(AuditLog entity);
    Optional<AuditLog> findById(Long id);
    List<AuditLog> findAll();
    List<AuditLog> findBySubjectTypeAndSubjectIdOrderByOccurredAtAsc(AuditSubjectType subjectType, Long subjectId);
}
