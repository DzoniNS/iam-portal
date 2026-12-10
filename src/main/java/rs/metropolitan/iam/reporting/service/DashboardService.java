package rs.metropolitan.iam.reporting.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import rs.metropolitan.iam.identity.model.RoleName;
import rs.metropolitan.iam.reporting.dto.DashboardView;
import rs.metropolitan.iam.reporting.repository.StatisticsRepository;
import rs.metropolitan.iam.security.CurrentUser;
import rs.metropolitan.iam.security.authorization.CanUseOwnRequests;

@Service
@CanUseOwnRequests
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class DashboardService {
    private final CurrentUser current;
    private final StatisticsRepository reports;
    private final StatisticsService statistics;
    public DashboardService(CurrentUser current, StatisticsRepository reports, StatisticsService statistics) {
        this.current = current; this.reports = reports; this.statistics = statistics;
    }
    public DashboardView get() {
        var actor = current.active();
        boolean manager = current.has(actor, RoleName.MANAGER);
        return new DashboardView(actor.getUsername(), actor.getFullName(),
            actor.getRoles().stream().map(r -> r.getName().name()).sorted().toList(),
            reports.ownCounts(actor.getId()), reports.ownRecent(actor.getId()),
            manager ? reports.managerPending(actor.getId()) : null,
            manager ? reports.subordinateRecent(actor.getId()) : List.of(),
            current.canReadAll(actor) ? statistics.global() : null,
            current.has(actor, RoleName.IT_SECURITY) ? reports.securityPending(actor.getId()) : null);
    }
}
