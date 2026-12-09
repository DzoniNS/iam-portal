package rs.metropolitan.iam.management;

import org.junit.jupiter.api.Test;
import rs.metropolitan.iam.common.*;
import static org.junit.jupiter.api.Assertions.*;

class ValidationTest {
    @Test
    void passwordBoundaryUsesUtf8Bytes() {
        assertDoesNotThrow(() -> InputValidation.password("x".repeat(72)));
        assertDoesNotThrow(() -> InputValidation.password("ž".repeat(36)));
        assertThrows(BusinessException.class, () -> InputValidation.password("ž".repeat(37)));
        assertThrows(BusinessException.class, () -> InputValidation.password("x".repeat(11)));
        assertThrows(BusinessException.class, () -> InputValidation.password(null));
    }

    @Test
    void searchTrimsAndLimitsUnboundedInput() {
        assertEquals("", InputValidation.search(null));
        assertEquals("test", InputValidation.search(" test "));
        assertThrows(BusinessException.class, () -> InputValidation.search("x".repeat(201)));
    }
}
