package rs.metropolitan.iam.identity.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import rs.metropolitan.iam.identity.model.*;

// Explicit operations: no physical delete API is exposed.
public interface UserRepository extends Repository<User, Long> {
    User save(User entity);
    Optional<User> findById(Long id);
    List<User> findAll();
    Optional<User> findByUsername(String username);
    Optional<User> findByEmail(String email);
    List<User> findByManagerId(Long managerId);

    @Query("select count(distinct u) from User u join u.roles r where u.status = :status and r.name = :role")
    long countByStatusAndRole(AccountStatus status, RoleName role);

    @Query(value = "select distinct u from User u left join u.roles r where " +
        "(lower(u.username) like lower(concat('%', :q, '%')) or lower(u.fullName) like lower(concat('%', :q, '%')) " +
        "or lower(u.email) like lower(concat('%', :q, '%'))) and (:status is null or u.status = :status) " +
        "and (:roleId is null or r.id = :roleId)",
        countQuery = "select count(distinct u) from User u left join u.roles r where " +
        "(lower(u.username) like lower(concat('%', :q, '%')) or lower(u.fullName) like lower(concat('%', :q, '%')) " +
        "or lower(u.email) like lower(concat('%', :q, '%'))) and (:status is null or u.status = :status) " +
        "and (:roleId is null or r.id = :roleId)")
    Page<User> search(String q, AccountStatus status, Long roleId, Pageable pageable);
}
