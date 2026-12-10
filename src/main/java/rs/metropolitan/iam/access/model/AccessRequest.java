package rs.metropolitan.iam.access.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Objects;
import rs.metropolitan.iam.identity.model.User;
import rs.metropolitan.iam.resource.model.ITResource;

@Entity
@Table(name = "access_requests", indexes = {
    @Index(name = "idx_requests_requester", columnList = "requester_id"),
    @Index(name = "idx_requests_resource", columnList = "resource_id"),
    @Index(name = "idx_requests_decided_by", columnList = "decided_by_id"),
    @Index(name = "idx_requests_submitted", columnList = "submitted_at"),
    @Index(name = "idx_requests_status_submitted", columnList = "status,submitted_at")
}, check = @CheckConstraint(name = "ck_requests_state", constraint =
    "length(trim(justification)) > 0 AND " +
    "((status = 'SUBMITTED' AND decided_by_id IS NULL AND decided_at IS NULL AND revoked_at IS NULL) OR " +
    "(status IN ('APPROVED','REJECTED','COMPLETED') AND decided_by_id IS NOT NULL AND decided_at IS NOT NULL AND revoked_at IS NULL) OR " +
    "(status = 'REVOKED' AND revoked_at IS NOT NULL AND ((decided_by_id IS NULL AND decided_at IS NULL) OR " +
    "(decided_by_id IS NOT NULL AND decided_at IS NOT NULL))))"))
public class AccessRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(nullable = false)
    private long version;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requester_id", nullable = false, foreignKey = @ForeignKey(name = "fk_requests_requester"))
    private User requester;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resource_id", nullable = false, foreignKey = @ForeignKey(name = "fk_requests_resource"))
    private ITResource resource;

    @NotBlank @Size(max = 2000)
    @Column(nullable = false, length = 2000)
    private String justification;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RequestStatus status = RequestStatus.SUBMITTED;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt = Instant.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by_id", foreignKey = @ForeignKey(name = "fk_requests_decider"))
    private User decidedBy;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "decision_note", length = 2000)
    private String decisionNote;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected AccessRequest() {}
    public AccessRequest(User requester, ITResource resource, String justification) {
        this.requester = Objects.requireNonNull(requester);
        this.resource = Objects.requireNonNull(resource);
        if (justification == null || justification.isBlank() || justification.length() > 2000) {
            throw new IllegalArgumentException("Justification must contain 1-2000 characters");
        }
        this.justification = justification;
    }

    public void approve(User actor) { approve(actor, "Odobreno."); }
    public void approve(User actor, String note) { decide(actor, RequestStatus.APPROVED, note); }
    public void reject(User actor, String note) {
        if (note == null || note.isBlank()) throw new IllegalArgumentException("Rejection reason is required");
        decide(actor, RequestStatus.REJECTED, note);
    }

    private void decide(User actor, RequestStatus decision, String note) {
        if (status != RequestStatus.SUBMITTED) {
            throw new IllegalStateException("Only submitted requests can be decided");
        }
        Objects.requireNonNull(actor);
        if (actor == requester || (actor.getId() != null && actor.getId().equals(requester.getId()))) {
            throw new IllegalArgumentException("Self decisions are forbidden");
        }
        if (note != null && note.length() > 2000) throw new IllegalArgumentException("Decision note is too long");
        decidedBy = actor;
        decisionNote = note == null || note.isBlank() ? "Odobreno." : note.trim();
        decidedAt = Instant.now();
        status = decision;
    }

    public void revoke() {
        if (status != RequestStatus.SUBMITTED && status != RequestStatus.APPROVED) {
            throw new IllegalStateException("Only pending requests can be revoked");
        }
        revokedAt = Instant.now();
        status = RequestStatus.REVOKED;
    }

    // Called only while creating a grant, within the same persistence transaction.
    void complete() {
        if (status != RequestStatus.APPROVED) {
            throw new IllegalStateException("Only approved requests can be completed");
        }
        status = RequestStatus.COMPLETED;
    }

    public Long getId() { return id; }
    public long getVersion() { return version; }
    public User getRequester() { return requester; }
    public ITResource getResource() { return resource; }
    public String getJustification() { return justification; }
    public RequestStatus getStatus() { return status; }
    public Instant getSubmittedAt() { return submittedAt; }
    public User getDecidedBy() { return decidedBy; }
    public Instant getDecidedAt() { return decidedAt; }
    public String getDecisionNote() { return decisionNote; }
    public Instant getRevokedAt() { return revokedAt; }
}
