package rs.metropolitan.iam.security.authorization;

import java.lang.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

/** Coarse role gate only. Future services must verify subordinate ownership and forbid self-approval. */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@PreAuthorize("hasRole('MANAGER')")
public @interface CanDecideRequests {}
