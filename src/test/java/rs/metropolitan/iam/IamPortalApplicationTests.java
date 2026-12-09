package rs.metropolitan.iam;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@org.springframework.test.context.ActiveProfiles("test")
@SpringBootTest
class IamPortalApplicationTests extends rs.metropolitan.iam.IsolatedPostgresTest {
    @Test
    void contextLoads() {
    }
}
