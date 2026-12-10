package rs.metropolitan.iam.security.authorization;

import java.lang.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

/** Role gate; RequestService also checks current roles, hierarchy and self decisions. */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@PreAuthorize("hasAnyRole('MANAGER', 'IT_SECURITY')")
public @interface CanDecideRequests {}
