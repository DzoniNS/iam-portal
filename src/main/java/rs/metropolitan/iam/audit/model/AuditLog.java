package rs.metropolitan.iam.audit.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Objects;
import org.hibernate.annotations.Immutable;
import rs.metropolitan.iam.identity.model.User;

@Entity
@Immutable
@Table(name = "audit_logs", indexes = {
    @Index(name = "idx_audit_actor", columnList = "actor_id"),
    @Index(name = "idx_audit_subject", columnList = "subject_type,subject_id"),
    @Index(name = "idx_audit_occurred", columnList = "occurred_at")
}, check = @CheckConstraint(name = "ck_audit_subject_id", constraint = "subject_id > 0"))
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_id", nullable = false, updatable = false,
        foreignKey = @ForeignKey(name = "fk_audit_actor"))
    private User actor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 40)
    private AuditAction action;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt = Instant.now();

    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", nullable = false, updatable = false, length = 30)
    private AuditSubjectType subjectType;

    // Polymorphic reference preserves history without a cascade to the subject.
    @Positive
    @Column(name = "subject_id", nullable = false, updatable = false)
    private Long subjectId;

    @Size(max = 2000)
    @Column(updatable = false, length = 2000)
    private String details;

    protected AuditLog() {}
    public AuditLog(User actor, AuditAction action, AuditSubjectType subjectType, Long subjectId, String details) {
        this.actor = Objects.requireNonNull(actor);
        this.action = Objects.requireNonNull(action);
        this.subjectType = Objects.requireNonNull(subjectType);
        if (subjectId == null || subjectId <= 0) {
            throw new IllegalArgumentException("Audit subject ID must be positive");
        }
        this.subjectId = subjectId;
        this.details = details;
    }

    @PreRemove
    private void preventDeletion() { throw new IllegalStateException("Audit history cannot be deleted"); }

    public Long getId() { return id; }
    public User getActor() { return actor; }
    public AuditAction getAction() { return action; }
    public Instant getOccurredAt() { return occurredAt; }
    public AuditSubjectType getSubjectType() { return subjectType; }
    public Long getSubjectId() { return subjectId; }
    public String getDetails() { return details; }
}
