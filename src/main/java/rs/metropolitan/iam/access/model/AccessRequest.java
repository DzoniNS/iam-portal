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
    @Index(name = "idx_requests_status_submitted", columnList = "status,submitted_at")
}, check = @CheckConstraint(name = "ck_requests_state", constraint =
    "length(trim(justification)) > 0 AND " +
    "((status = 'SUBMITTED' AND decided_by_id IS NULL AND decided_at IS NULL) OR " +
    "(status IN ('APPROVED','REJECTED','COMPLETED') AND decided_by_id IS NOT NULL AND decided_at IS NOT NULL))"))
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

    protected AccessRequest() {}
    public AccessRequest(User requester, ITResource resource, String justification) {
        this.requester = Objects.requireNonNull(requester);
        this.resource = Objects.requireNonNull(resource);
        if (justification == null || justification.isBlank() || justification.length() > 2000) {
            throw new IllegalArgumentException("Justification must contain 1-2000 characters");
        }
        this.justification = justification;
    }

    public void approve(User actor) { decide(actor, RequestStatus.APPROVED); }
    public void reject(User actor) { decide(actor, RequestStatus.REJECTED); }

    private void decide(User actor, RequestStatus decision) {
        if (status != RequestStatus.SUBMITTED) {
            throw new IllegalStateException("Only submitted requests can be decided");
        }
        decidedBy = Objects.requireNonNull(actor);
        decidedAt = Instant.now();
        status = decision;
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
}
