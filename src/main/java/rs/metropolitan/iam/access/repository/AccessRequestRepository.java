package rs.metropolitan.iam.access.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;
import rs.metropolitan.iam.access.model.*;

// Explicit operations: no physical delete API is exposed.
public interface AccessRequestRepository extends Repository<AccessRequest, Long> {
    boolean existsByRequesterIdAndResourceIdAndStatusIn(Long requesterId, Long resourceId, java.util.Collection<RequestStatus> statuses);

    @org.springframework.data.jpa.repository.Query("select r from AccessRequest r where " +
        "(:owner is null or r.requester.id = :owner) and " +
        "(:manager is null or r.requester.manager.id = :manager) and " +
        "(:status is null or r.status = :status) and " +
        "(lower(r.requester.username) like lower(concat('%', :q, '%')) or " +
        "lower(r.requester.fullName) like lower(concat('%', :q, '%')) or " +
        "lower(r.resource.name) like lower(concat('%', :q, '%')) or " +
        "lower(r.resource.code) like lower(concat('%', :q, '%')))")
    org.springframework.data.domain.Page<AccessRequest> search(Long owner, Long manager, RequestStatus status,
        String q, org.springframework.data.domain.Pageable pageable);
    AccessRequest save(AccessRequest entity);
    Optional<AccessRequest> findById(Long id);
    List<AccessRequest> findAll();
    List<AccessRequest> findByRequesterId(Long requesterId);
    List<AccessRequest> findByStatus(RequestStatus status);
}
