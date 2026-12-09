package rs.metropolitan.iam.resource.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import rs.metropolitan.iam.resource.model.*;

// Explicit operations: no physical delete API is exposed.
public interface ITResourceRepository extends Repository<ITResource, Long> {
    ITResource save(ITResource entity);
    Optional<ITResource> findById(Long id);
    List<ITResource> findAll();
    Optional<ITResource> findByCode(String code);
    @Query("select r from ITResource r where (:active is null or r.active = :active) and " +
        "(lower(r.code) like lower(concat('%', :q, '%')) or lower(r.name) like lower(concat('%', :q, '%')) " +
        "or lower(r.description) like lower(concat('%', :q, '%')))")
    Page<ITResource> search(String q, Boolean active, Pageable pageable);
}
