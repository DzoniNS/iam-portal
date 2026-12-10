package rs.metropolitan.iam.access.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;
import rs.metropolitan.iam.access.model.*;

// Explicit operations: no physical delete API is exposed.
public interface AccessGrantRepository extends Repository<AccessGrant, Long> {
    @org.springframework.data.jpa.repository.Query("select g from AccessGrant g where " +
        "lower(g.request.requester.username) like lower(concat('%', :q, '%')) or " +
        "lower(g.request.resource.name) like lower(concat('%', :q, '%')) or " +
        "lower(g.request.resource.code) like lower(concat('%', :q, '%'))")
    org.springframework.data.domain.Page<AccessGrant> search(String q, org.springframework.data.domain.Pageable pageable);
    boolean existsByRequestRequesterIdAndRequestResourceId(Long requesterId, Long resourceId);
    AccessGrant save(AccessGrant entity);
    Optional<AccessGrant> findById(Long id);
    List<AccessGrant> findAll();
    Optional<AccessGrant> findByRequestId(Long requestId);
}
