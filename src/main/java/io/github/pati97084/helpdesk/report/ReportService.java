package io.github.pati97084.helpdesk.report;

import io.github.pati97084.helpdesk.agent.Agent;
import io.github.pati97084.helpdesk.agent.AgentRepository;
import io.github.pati97084.helpdesk.common.BusinessRuleException;
import io.github.pati97084.helpdesk.satisfaction.SatisfactionRepository;
import io.github.pati97084.helpdesk.sla.BusinessCalendar;
import io.github.pati97084.helpdesk.ticket.TicketPriority;
import io.github.pati97084.helpdesk.ticket.TicketRepository;
import io.github.pati97084.helpdesk.ticket.TicketStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ReportService {

    static final long MAX_PERIOD_DAYS = 366;

    private final TicketRepository tickets;
    private final AgentRepository agents;
    private final SatisfactionRepository ratings;
    private final BusinessCalendar calendar;

    public ReportService(TicketRepository tickets, AgentRepository agents, SatisfactionRepository ratings,
                         BusinessCalendar calendar) {
        this.tickets = tickets;
        this.agents = agents;
        this.ratings = ratings;
        this.calendar = calendar;
    }

    public SummaryReport summary(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new BusinessRuleException("'to' must not be before 'from'");
        }
        if (ChronoUnit.DAYS.between(from, to) >= MAX_PERIOD_DAYS) {
            throw new BusinessRuleException("Reports can cover at most " + MAX_PERIOD_DAYS + " days");
        }
        Instant start = from.atStartOfDay(calendar.zone()).toInstant();
        Instant end = to.plusDays(1).atStartOfDay(calendar.zone()).toInstant();

        long created = tickets.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(start, end);
        long resolved = tickets.countByResolvedAtGreaterThanEqualAndResolvedAtLessThan(start, end);
        long resolvedLate =
                tickets.countByResolvedAtGreaterThanEqualAndResolvedAtLessThanAndResolutionBreachedTrue(start, end);

        List<Object[]> samples = tickets.firstResponseSamples(start, end);
        long lateResponses = 0;
        long responseSeconds = 0;
        for (Object[] row : samples) {
            Instant createdAt = (Instant) row[0];
            Instant respondedAt = (Instant) row[1];
            if (Boolean.TRUE.equals(row[2])) {
                lateResponses++;
            }
            responseSeconds += calendar.businessTimeBetween(createdAt, respondedAt).getSeconds();
        }
        Double averageFirstResponseMinutes = samples.isEmpty()
                ? null
                : Math.round(responseSeconds / 60.0 / samples.size() * 10) / 10.0;

        return new SummaryReport(
                from,
                to,
                created,
                resolved,
                backlogByStatus(),
                backlogByPriority(),
                SlaCompliance.of(samples.size(), lateResponses),
                SlaCompliance.of(resolved, resolvedLate),
                averageFirstResponseMinutes,
                satisfaction(start, end),
                workloads(start, end));
    }

    private SatisfactionSummary satisfaction(Instant start, Instant end) {
        Map<Integer, Long> counts = new HashMap<>();
        for (Object[] row : ratings.countByScore(start, end)) {
            counts.put(((Number) row[0]).intValue(), ((Number) row[1]).longValue());
        }
        return SatisfactionSummary.of(counts);
    }

    private Map<TicketStatus, Long> backlogByStatus() {
        Map<TicketStatus, Long> counts = new EnumMap<>(TicketStatus.class);
        for (TicketStatus status : TicketStatus.ACTIVE) {
            counts.put(status, 0L);
        }
        for (Object[] row : tickets.countByStatus(TicketStatus.ACTIVE)) {
            counts.put((TicketStatus) row[0], ((Number) row[1]).longValue());
        }
        return counts;
    }

    private Map<TicketPriority, Long> backlogByPriority() {
        Map<TicketPriority, Long> counts = new EnumMap<>(TicketPriority.class);
        for (TicketPriority priority : TicketPriority.values()) {
            counts.put(priority, 0L);
        }
        for (Object[] row : tickets.countByPriority(TicketStatus.ACTIVE)) {
            counts.put((TicketPriority) row[0], ((Number) row[1]).longValue());
        }
        return counts;
    }

    private List<AgentWorkload> workloads(Instant start, Instant end) {
        Map<Long, Long> active = toMap(tickets.activeCountsByAssignee(TicketStatus.ACTIVE));
        Map<Long, Long> resolved = toMap(tickets.resolvedCountsByAssignee(start, end));
        return agents.findAllByOrderByDisplayNameAsc().stream()
                .map(agent -> workload(agent, active, resolved))
                .toList();
    }

    private static AgentWorkload workload(Agent agent, Map<Long, Long> active, Map<Long, Long> resolved) {
        return new AgentWorkload(
                agent.getId(),
                agent.getDisplayName(),
                agent.getTeam() == null ? null : agent.getTeam().getName(),
                agent.isActive(),
                active.getOrDefault(agent.getId(), 0L),
                agent.getMaxOpenTickets(),
                resolved.getOrDefault(agent.getId(), 0L));
    }

    private static Map<Long, Long> toMap(List<Object[]> rows) {
        Map<Long, Long> result = new HashMap<>();
        for (Object[] row : rows) {
            result.put((Long) row[0], ((Number) row[1]).longValue());
        }
        return result;
    }
}
