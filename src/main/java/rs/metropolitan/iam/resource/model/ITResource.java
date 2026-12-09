package rs.metropolitan.iam.resource.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Objects;

@Entity
@Table(name = "resources", uniqueConstraints = @UniqueConstraint(name = "uk_resources_code", columnNames = "code"))
public class ITResource {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank @Size(max = 80)
    @Column(nullable = false, length = 80)
    private String code;

    @NotBlank @Size(max = 160)
    @Column(nullable = false, length = 160)
    private String name;

    @Size(max = 2000)
    @Column(length = 2000)
    private String description;

    @Column(nullable = false)
    private boolean active = true;

    protected ITResource() {}
    public ITResource(String code, String name, String description) {
        this.code = Objects.requireNonNull(code);
        this.name = Objects.requireNonNull(name);
        this.description = description;
    }

    public void deactivate() { active = false; }
    public void activate() { active = true; }
    public void updateDetails(String code, String name, String description) {
        this.code = Objects.requireNonNull(code);
        this.name = Objects.requireNonNull(name);
        this.description = description;
    }
    @PreRemove
    private void preventDeletion() {
        throw new IllegalStateException("Deactivate resources instead of deleting them");
    }
    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public boolean isActive() { return active; }
}
