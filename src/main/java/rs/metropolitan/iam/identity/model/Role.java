package rs.metropolitan.iam.identity.model;

import jakarta.persistence.*;
import java.util.Objects;

@Entity
@Table(name = "roles", uniqueConstraints = @UniqueConstraint(name = "uk_roles_name", columnNames = "name"))
public class Role {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RoleName name;

    protected Role() {}
    public Role(RoleName name) { this.name = Objects.requireNonNull(name); }
    public Long getId() { return id; }
    public RoleName getName() { return name; }
}
