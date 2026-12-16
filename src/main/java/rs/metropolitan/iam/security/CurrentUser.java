package rs.metropolitan.iam.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import rs.metropolitan.iam.identity.model.*;
import rs.metropolitan.iam.identity.repository.UserRepository;

@Component
public class CurrentUser {
    private final UserRepository users;
    public CurrentUser(UserRepository users) { this.users = users; }

    public User active() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof PortalUserDetails principal)) {
            throw new AccessDeniedException("Prijava je obavezna.");
        }
        var user = users.findById(principal.getId())
            .orElseThrow(() -> new AccessDeniedException("Nalog nije dostupan."));
        if (user.getStatus() != AccountStatus.ACTIVE) throw new AccessDeniedException("Nalog nije aktivan.");
        if (user.getSecurityVersion() != principal.getSecurityVersion())
            throw new AccessDeniedException("Podaci naloga su promenjeni. Prijavite se ponovo.");
        return user;
    }

    public User admin() {
        var user = active();
        if (user.getRoles().stream().noneMatch(role -> role.getName() == RoleName.IAM_ADMIN)) {
            throw new AccessDeniedException("Administratorska uloga je obavezna.");
        }
        return user;
    }

    public boolean has(User user, RoleName role) {
        return user.getRoles().stream().anyMatch(r -> r.getName() == role);
    }

    public boolean canReadAll(User user) {
        return has(user, RoleName.IAM_ADMIN) || has(user, RoleName.IT_SECURITY) || has(user, RoleName.AUDITOR);
    }

    public User reader() {
        User user = active();
        if (!canReadAll(user)) throw new AccessDeniedException("Nemate pravo pregleda globalnih podataka.");
        return user;
    }
}
