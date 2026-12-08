package rs.metropolitan.iam.security;

import java.util.Collection;
import org.springframework.security.core.GrantedAuthority;

// A detached session principal: no JPA entity or lazy collection in the session.
public class PortalUserDetails extends org.springframework.security.core.userdetails.User {
    private final Long id;
    private final String fullName;

    public PortalUserDetails(Long id, String username, String fullName, String passwordHash,
                             boolean enabled, Collection<? extends GrantedAuthority> authorities) {
        super(username, passwordHash, enabled, true, true, true, authorities);
        this.id = id;
        this.fullName = fullName;
    }

    public Long getId() { return id; }
    public String getFullName() { return fullName; }
}
