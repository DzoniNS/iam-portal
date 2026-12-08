package rs.metropolitan.iam.access.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;
import rs.metropolitan.iam.access.model.*;

// Explicit operations: no physical delete API is exposed.
public interface AccessRequestRepository extends Repository<AccessRequest, Long> {
    AccessRequest save(AccessRequest entity);
    Optional<AccessRequest> findById(Long id);
    List<AccessRequest> findAll();
    List<AccessRequest> findByRequesterId(Long requesterId);
    List<AccessRequest> findByStatus(RequestStatus status);
}
