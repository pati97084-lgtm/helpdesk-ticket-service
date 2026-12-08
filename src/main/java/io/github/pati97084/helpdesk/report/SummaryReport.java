package io.github.pati97084.helpdesk.report;

import io.github.pati97084.helpdesk.ticket.TicketPriority;
import io.github.pati97084.helpdesk.ticket.TicketStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Period figures ({@code created}, {@code resolved}, SLA compliance, satisfaction) cover
 * {@code from} to {@code to} inclusive in the desk's time zone. Backlog figures are a
 * snapshot of now.
 *
 * @param averageFirstResponseMinutes mean business minutes to first reply; null if none
 */
public record SummaryReport(
        LocalDate from,
        LocalDate to,
        long created,
        long resolved,
        Map<TicketStatus, Long> backlogByStatus,
        Map<TicketPriority, Long> backlogByPriority,
        SlaCompliance firstResponse,
        SlaCompliance resolution,
        Double averageFirstResponseMinutes,
        SatisfactionSummary satisfaction,
        List<AgentWorkload> agents) {
}
