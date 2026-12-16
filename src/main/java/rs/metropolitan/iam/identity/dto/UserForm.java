package rs.metropolitan.iam.identity.dto;

import jakarta.validation.constraints.*;
import java.util.HashSet;
import java.util.Set;

// No password/hash field: edit binding cannot change credentials or account state.
public class UserForm {
    @NotBlank @Size(max = 80)
    private String username;
    @NotBlank @Email @Size(max = 254)
    private String email;
    @NotBlank @Size(max = 160)
    private String fullName;
    @NotNull
    private Set<@NotNull @Positive Long> roleIds = new HashSet<>();
    @Positive
    private Long managerId;
    public String getUsername() { return username; }
    public void setUsername(String value) { username = value; }
    public String getEmail() { return email; }
    public void setEmail(String value) { email = value; }
    public String getFullName() { return fullName; }
    public void setFullName(String value) { fullName = value; }
    public Set<Long> getRoleIds() { return roleIds; }
    public void setRoleIds(Set<Long> value) { roleIds = value; }
    public Long getManagerId() { return managerId; }
    public void setManagerId(Long value) { managerId = value; }
}
