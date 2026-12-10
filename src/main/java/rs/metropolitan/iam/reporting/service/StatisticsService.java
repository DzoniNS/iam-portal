package rs.metropolitan.iam.reporting.service;

import java.time.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import rs.metropolitan.iam.audit.service.AuditService;
import rs.metropolitan.iam.reporting.dto.StatisticsView;
import rs.metropolitan.iam.reporting.repository.StatisticsRepository;
import rs.metropolitan.iam.security.CurrentUser;
import rs.metropolitan.iam.security.authorization.CanReadAll;

@Service
@CanReadAll
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class StatisticsService {
    private final StatisticsRepository reports;
    private final AuditService audit;
    private final CurrentUser current;
    private final Clock clock;
    public StatisticsService(StatisticsRepository reports, AuditService audit, CurrentUser current, Clock clock) {
        this.reports = reports; this.audit = audit; this.current = current; this.clock = clock;
    }
    public StatisticsView global() {
        current.reader();
        return new StatisticsView(reports.users(), reports.resources(), reports.globalCounts(), reports.grants(),
            reports.popular(), reports.daily(LocalDate.now(clock.withZone(ZoneOffset.UTC))), audit.latest());
    }
}
