package rs.metropolitan.iam.reporting.dto;

import java.time.Instant;
import java.util.List;
import rs.metropolitan.iam.access.model.RequestStatus;

public record DashboardView(String username, String fullName, List<String> roles,
        List<StatisticsView.StatusCount> ownCounts, List<RequestSummary> ownRecent,
        Long managerPending, List<RequestSummary> subordinateRecent,
        StatisticsView global, Long securityPending) {
    public record RequestSummary(Long id, String requester, String resource, RequestStatus status, Instant submittedAt) {}
    public long ownTotal() { return ownCounts.stream().mapToLong(StatisticsView.StatusCount::count).sum(); }
}
