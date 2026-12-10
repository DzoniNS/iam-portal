package rs.metropolitan.iam.reporting.dto;

import java.time.LocalDate;
import java.util.List;
import rs.metropolitan.iam.access.model.RequestStatus;
import rs.metropolitan.iam.audit.dto.AuditView;

public record StatisticsView(Totals users, Totals resources, List<StatusCount> statuses, long grants,
                             List<ResourceCount> popular, List<DailyCount> daily, List<AuditView> latestAudit) {
    public record Totals(long total, long active) { public long inactive() { return total - active; } }
    public record StatusCount(RequestStatus status, long count) {}
    public record ResourceCount(String name, long count) {}
    public record DailyCount(LocalDate day, long count) {}
    public long totalRequests() { return statuses.stream().mapToLong(StatusCount::count).sum(); }
    public long count(RequestStatus status) {
        return statuses.stream().filter(c -> c.status() == status).mapToLong(StatusCount::count).sum();
    }
    public long dailyMax() { return Math.max(1, daily.stream().mapToLong(DailyCount::count).max().orElse(0)); }
}
