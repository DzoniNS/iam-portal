package rs.metropolitan.iam.resource.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;
import rs.metropolitan.iam.resource.model.*;

// Explicit operations: no physical delete API is exposed.
public interface ITResourceRepository extends Repository<ITResource, Long> {
    ITResource save(ITResource entity);
    Optional<ITResource> findById(Long id);
    List<ITResource> findAll();
    Optional<ITResource> findByCode(String code);
}
