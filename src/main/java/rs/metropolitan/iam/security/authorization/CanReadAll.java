package rs.metropolitan.iam.security.authorization;

import java.lang.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

/** Read-only access to all requests, audit history and statistics. */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@PreAuthorize("hasAnyRole('IAM_ADMIN', 'IT_SECURITY', 'AUDITOR')")
public @interface CanReadAll {}
