package rs.metropolitan.iam.reporting;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import rs.metropolitan.iam.audit.dto.AuditFilter;
import rs.metropolitan.iam.common.BusinessException;
import static org.junit.jupiter.api.Assertions.*;

class AuditFilterTest {
    @Test void validatesBoundsAndDates() {
        assertThrows(BusinessException.class, () -> new AuditFilter("", null, null, null, LocalDate.of(1800,1,1), null, 0));
        assertThrows(BusinessException.class, () -> new AuditFilter("", null, null, null, null, LocalDate.of(9999,1,1), 0));
        assertThrows(BusinessException.class, () -> new AuditFilter("", null, null, -1L, null, null, 0));
        assertEquals("test", new AuditFilter(" test ", null, null, null, null, null, 0).q());
    }
}
