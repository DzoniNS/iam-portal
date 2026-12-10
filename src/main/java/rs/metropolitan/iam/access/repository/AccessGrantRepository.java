package rs.metropolitan.iam.access.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;
import rs.metropolitan.iam.access.model.*;

// Explicit operations: no physical delete API is exposed.
public interface AccessGrantRepository extends Repository<AccessGrant, Long> {
    boolean existsByRequestRequesterIdAndRequestResourceId(Long requesterId, Long resourceId);
    AccessGrant save(AccessGrant entity);
    Optional<AccessGrant> findById(Long id);
    List<AccessGrant> findAll();
    Optional<AccessGrant> findByRequestId(Long requestId);
}
