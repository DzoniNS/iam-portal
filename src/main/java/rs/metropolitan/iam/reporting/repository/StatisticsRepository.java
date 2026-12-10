package rs.metropolitan.iam.reporting.repository;

import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import rs.metropolitan.iam.access.model.RequestStatus;
import rs.metropolitan.iam.reporting.dto.StatisticsView.*;
import rs.metropolitan.iam.reporting.dto.DashboardView.RequestSummary;

@Repository
public class StatisticsRepository {
    private final JdbcTemplate jdbc;
    public StatisticsRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Totals users() {
        return jdbc.queryForObject("select count(*), count(*) filter (where status='ACTIVE') from users",
            (rs, row) -> new Totals(rs.getLong(1), rs.getLong(2)));
    }
    public Totals resources() {
        return jdbc.queryForObject("select count(*), count(*) filter (where active) from resources",
            (rs, row) -> new Totals(rs.getLong(1), rs.getLong(2)));
    }
    public long grants() { return jdbc.queryForObject("select count(*) from access_grants", Long.class); }
    public List<StatusCount> globalCounts() { return counts("", new Object[0]); }
    public List<StatusCount> ownCounts(long userId) { return counts("where requester_id=?", new Object[]{userId}); }
    private List<StatusCount> counts(String clause, Object[] args) {
        Map<RequestStatus, Long> found = new EnumMap<>(RequestStatus.class);
        jdbc.query("select status, count(*) from access_requests " + clause + " group by status",
            (org.springframework.jdbc.core.RowCallbackHandler) rs -> found.put(RequestStatus.valueOf(rs.getString(1)), rs.getLong(2)), args);
        return Arrays.stream(RequestStatus.values()).map(s -> new StatusCount(s, found.getOrDefault(s, 0L))).toList();
    }
    public List<ResourceCount> popular() {
        return jdbc.query("select r.name, count(*) as total from access_requests a join resources r on r.id=a.resource_id " +
            "group by r.id, r.name order by total desc, r.id limit 5",
            (rs, row) -> new ResourceCount(rs.getString(1), rs.getLong(2)));
    }
    public List<DailyCount> daily(LocalDate today) {
        LocalDate first = today.minusDays(29);
        Map<LocalDate, Long> found = new HashMap<>();
        jdbc.query("select (submitted_at at time zone 'UTC')::date as day, count(*) from access_requests " +
            "where submitted_at >= ? and submitted_at < ? group by day order by day",
            (org.springframework.jdbc.core.RowCallbackHandler) rs -> found.put(rs.getObject(1, LocalDate.class), rs.getLong(2)),
            Timestamp.from(first.atStartOfDay(ZoneOffset.UTC).toInstant()),
            Timestamp.from(today.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant()));
        return first.datesUntil(today.plusDays(1)).map(d -> new DailyCount(d, found.getOrDefault(d, 0L))).toList();
    }
    public long managerPending(long managerId) {
        return jdbc.queryForObject("select count(*) from access_requests a join users u on u.id=a.requester_id " +
            "where u.manager_id=? and a.requester_id<>? and a.status='SUBMITTED'", Long.class, managerId, managerId);
    }
    public long securityPending(long actorId) {
        return jdbc.queryForObject("select count(*) from access_requests where status='SUBMITTED' and requester_id<>?", Long.class, actorId);
    }
    public List<RequestSummary> ownRecent(long userId) { return recent("a.requester_id=?", userId); }
    public List<RequestSummary> subordinateRecent(long managerId) { return recent("u.manager_id=?", managerId); }
    private List<RequestSummary> recent(String clause, long id) {
        return jdbc.query("select a.id, u.username, r.name, a.status, a.submitted_at from access_requests a " +
            "join users u on u.id=a.requester_id join resources r on r.id=a.resource_id where " + clause +
            " order by a.submitted_at desc, a.id desc limit 5", (rs, row) -> new RequestSummary(rs.getLong(1),
                rs.getString(2), rs.getString(3), RequestStatus.valueOf(rs.getString(4)), rs.getTimestamp(5).toInstant()), id);
    }
}
