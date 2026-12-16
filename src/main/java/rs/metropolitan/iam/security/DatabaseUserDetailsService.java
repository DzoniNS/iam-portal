package rs.metropolitan.iam.security;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.metropolitan.iam.identity.model.AccountStatus;
import rs.metropolitan.iam.identity.repository.UserRepository;

@Service
public class DatabaseUserDetailsService implements UserDetailsService {
    private final UserRepository users;

    public DatabaseUserDetailsService(UserRepository users) { this.users = users; }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        var user = users.findByUsername(username)
            .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
        var authorities = user.getRoles().stream()
            .map(role -> new SimpleGrantedAuthority("ROLE_" + role.getName().name()))
            .toList();
        boolean hasPassword = user.getPasswordHash() != null && !user.getPasswordHash().isBlank();
        return new PortalUserDetails(user.getId(), user.getUsername(), user.getFullName(),
            hasPassword ? user.getPasswordHash() : "",
            user.getStatus() == AccountStatus.ACTIVE && hasPassword, authorities, user.getSecurityVersion());
    }
}
