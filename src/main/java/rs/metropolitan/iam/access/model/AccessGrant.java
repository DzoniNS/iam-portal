package rs.metropolitan.iam.access.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Objects;
import rs.metropolitan.iam.identity.model.User;

@Entity
@Table(name = "access_grants",
    uniqueConstraints = @UniqueConstraint(name = "uk_grants_request", columnNames = "request_id"),
    indexes = @Index(name = "idx_grants_granted_by", columnList = "granted_by_id"))
public class AccessGrant {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // User and resource are obtained through request; they are not duplicated here.
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "request_id", nullable = false, foreignKey = @ForeignKey(name = "fk_grants_request"))
    private AccessRequest request;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "granted_by_id", nullable = false, foreignKey = @ForeignKey(name = "fk_grants_actor"))
    private User grantedBy;

    @Column(name = "granted_at", nullable = false, updatable = false)
    private Instant grantedAt = Instant.now();

    protected AccessGrant() {}
    public AccessGrant(AccessRequest request, User grantedBy) {
        this.request = Objects.requireNonNull(request);
        this.grantedBy = Objects.requireNonNull(grantedBy);
        request.complete();
    }

    @PrePersist
    private void validateRequest() {
        if (request.getStatus() != RequestStatus.COMPLETED) {
            throw new IllegalStateException("A grant requires a completed request");
        }
    }

    public Long getId() { return id; }
    public AccessRequest getRequest() { return request; }
    public User getGrantedBy() { return grantedBy; }
    public Instant getGrantedAt() { return grantedAt; }
}
