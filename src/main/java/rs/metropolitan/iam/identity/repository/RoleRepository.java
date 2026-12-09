package rs.metropolitan.iam.identity.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;
import rs.metropolitan.iam.identity.model.*;

// Explicit operations: no physical delete API is exposed.
public interface RoleRepository extends Repository<Role, Long> {
    Role save(Role entity);
    Optional<Role> findById(Long id);
    List<Role> findAll();
    List<Role> findAllById(Iterable<Long> ids);
    Optional<Role> findByName(RoleName name);
}
