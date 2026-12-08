package io.github.pati97084.helpdesk.ticket;

import io.github.pati97084.helpdesk.agent.Agent;
import io.github.pati97084.helpdesk.agent.AgentRepository;
import io.github.pati97084.helpdesk.team.Team;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Chooses who gets a ticket automatically: the active team member with the fewest
 * active tickets who is below their capacity. Ties go to whoever was assigned least
 * recently, which spreads work round-robin when everyone is equally busy.
 */
@Service
@Transactional(readOnly = true)
public class AssignmentService {

    private final AgentRepository agents;
    private final TicketRepository tickets;

    public AssignmentService(AgentRepository agents, TicketRepository tickets) {
        this.agents = agents;
        this.tickets = tickets;
    }

    public Optional<Agent> pickAgent(Team team) {
        List<Agent> candidates = agents.findByTeamIdAndActiveTrue(team.getId());
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        Map<Long, Long> load = currentLoad(candidates);
        return candidates.stream()
                .filter(agent -> load.getOrDefault(agent.getId(), 0L) < agent.getMaxOpenTickets())
                .min(Comparator.comparingLong((Agent agent) -> load.getOrDefault(agent.getId(), 0L))
                        .thenComparing(Agent::getLastAssignedAt, Comparator.nullsFirst(Comparator.<Instant>naturalOrder()))
                        .thenComparing(Agent::getId));
    }

    public long activeTicketCount(Long agentId) {
        return tickets.countByAssigneeIdAndStatusIn(agentId, TicketStatus.ACTIVE);
    }

    private Map<Long, Long> currentLoad(List<Agent> candidates) {
        List<Long> ids = candidates.stream().map(Agent::getId).toList();
        Map<Long, Long> load = new HashMap<>();
        for (Object[] row : tickets.countByAssignee(ids, TicketStatus.ACTIVE)) {
            load.put((Long) row[0], ((Number) row[1]).longValue());
        }
        return load;
    }
}
