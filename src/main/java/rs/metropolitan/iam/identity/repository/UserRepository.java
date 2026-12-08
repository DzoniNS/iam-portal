package rs.metropolitan.iam.identity.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;
import rs.metropolitan.iam.identity.model.*;

// Explicit operations: no physical delete API is exposed.
public interface UserRepository extends Repository<User, Long> {
    User save(User entity);
    Optional<User> findById(Long id);
    List<User> findAll();
    Optional<User> findByUsername(String username);
    List<User> findByManagerId(Long managerId);
}
