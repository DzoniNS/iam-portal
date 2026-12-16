package rs.metropolitan.iam.identity.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

@Entity
@Table(name = "users", uniqueConstraints = {
    @UniqueConstraint(name = "uk_users_username", columnNames = "username"),
    @UniqueConstraint(name = "uk_users_email", columnNames = "email")
}, indexes = @Index(name = "idx_users_manager", columnList = "manager_id"),
    check = @CheckConstraint(name = "ck_users_not_own_manager", constraint = "manager_id IS NULL OR manager_id <> id"))
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank @Size(max = 80)
    @Column(nullable = false, length = 80)
    private String username;

    @NotBlank @Email @Size(max = 254)
    @Column(nullable = false, length = 254)
    private String email;

    @NotBlank @Size(max = 160)
    @Column(name = "full_name", nullable = false, length = 160)
    private String fullName;

    // BCrypt hash only; the plaintext password never belongs in an entity.
    @Column(name = "password_hash", length = 255)
    private String passwordHash;

    @Column(name = "security_version", nullable = false)
    @org.hibernate.annotations.ColumnDefault("0")
    private long securityVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AccountStatus status = AccountStatus.ACTIVE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "manager_id", foreignKey = @ForeignKey(name = "fk_users_manager"))
    private User manager;

    @ManyToMany
    @JoinTable(name = "user_roles",
        joinColumns = @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_user_roles_user")),
        inverseJoinColumns = @JoinColumn(name = "role_id", nullable = false, foreignKey = @ForeignKey(name = "fk_user_roles_role")),
        indexes = @Index(name = "idx_user_roles_user", columnList = "user_id"))
    private Set<Role> roles = new HashSet<>();

    protected User() {}

    public User(String username, String email, String fullName) {
        this.username = Objects.requireNonNull(username);
        this.email = Objects.requireNonNull(email);
        this.fullName = Objects.requireNonNull(fullName);
    }

    public void assignManager(User manager) {
        if (manager == this || (manager != null && id != null && id.equals(manager.getId()))) {
            throw new IllegalArgumentException("A user cannot be their own manager");
        }
        this.manager = manager;
    }

    public void addRole(Role role) { if (roles.add(Objects.requireNonNull(role))) securityVersion++; }
    public void deactivate() { if (status != AccountStatus.INACTIVE) securityVersion++; status = AccountStatus.INACTIVE; }
    public void activate() { if (status != AccountStatus.ACTIVE) securityVersion++; status = AccountStatus.ACTIVE; }

    public void updateDetails(String username, String email, String fullName) {
        if (!Objects.equals(this.username, username)) securityVersion++;
        this.username = Objects.requireNonNull(username);
        this.email = Objects.requireNonNull(email);
        this.fullName = Objects.requireNonNull(fullName);
    }

    public void replaceRoles(Set<Role> roles) {
        Objects.requireNonNull(roles);
        if (!this.roles.equals(roles)) securityVersion++;
        this.roles.clear();
        this.roles.addAll(Objects.requireNonNull(roles));
    }

    public void changePasswordHash(String hash) {
        if (hash == null || !hash.matches("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}")) {
            throw new IllegalArgumentException("A BCrypt password hash is required");
        }
        passwordHash = hash;
        securityVersion++;
    }

    @PreRemove
    private void preventDeletion() {
        throw new IllegalStateException("Deactivate user accounts instead of deleting them");
    }

    public Long getId() { return id; }
    public long getSecurityVersion() { return securityVersion; }
    public String getUsername() { return username; }
    public String getEmail() { return email; }
    public String getFullName() { return fullName; }
    public String getPasswordHash() { return passwordHash; }
    public AccountStatus getStatus() { return status; }
    public User getManager() { return manager; }
    public Set<Role> getRoles() { return Collections.unmodifiableSet(roles); }
}
