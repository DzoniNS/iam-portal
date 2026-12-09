package rs.metropolitan.iam;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

// Highest-priority test properties prevent inherited Windows datasource settings
// from redirecting destructive test setup to the demonstration database.
public abstract class IsolatedPostgresTest {
    @DynamicPropertySource
    static void isolatedDatabase(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", () -> "jdbc:postgresql://127.0.0.1:55432/iam_test");
        properties.add("spring.datasource.username", () -> "iam_test");
        properties.add("spring.datasource.password", () -> "");
        properties.add("spring.jpa.hibernate.ddl-auto", () -> "create");
        properties.add("iam.demo.enabled", () -> "false");
    }
}
