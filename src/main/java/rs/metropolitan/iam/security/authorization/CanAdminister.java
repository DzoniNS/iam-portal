package rs.metropolitan.iam.security.authorization;

import java.lang.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

/** Administrative operations; RequestService also enforces approved state before fulfillment. */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@PreAuthorize("hasRole('IAM_ADMIN')")
public @interface CanAdminister {}
