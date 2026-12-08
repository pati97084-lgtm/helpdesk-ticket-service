package io.github.pati97084.helpdesk.agent;

import io.github.pati97084.helpdesk.common.BusinessRuleException;
import io.github.pati97084.helpdesk.common.ConflictException;
import io.github.pati97084.helpdesk.common.NotFoundException;
import io.github.pati97084.helpdesk.team.Team;
import io.github.pati97084.helpdesk.team.TeamService;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AgentService {

    public static final int DEFAULT_CAPACITY = 20;

    private final AgentRepository agents;
    private final TeamService teamService;
    private final Clock clock;

    public AgentService(AgentRepository agents, TeamService teamService, Clock clock) {
        this.agents = agents;
        this.teamService = teamService;
        this.clock = clock;
    }

    public AgentResponse create(CreateAgentRequest request) {
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        if (agents.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An agent with e-mail " + email + " already exists");
        }
        Team team = request.teamId() == null ? null : teamService.require(request.teamId());
        int capacity = request.maxOpenTickets() == null ? DEFAULT_CAPACITY : request.maxOpenTickets();
        Agent agent = new Agent(email, request.displayName().strip(), request.role(), team, capacity, clock.instant());
        return AgentResponse.from(agents.save(agent));
    }

    @Transactional(readOnly = true)
    public List<AgentResponse> list(Long teamId) {
        List<Agent> result = teamId == null
                ? agents.findAllByOrderByDisplayNameAsc()
                : agents.findByTeamIdOrderByDisplayNameAsc(teamId);
        return result.stream().map(AgentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public AgentResponse get(Long agentId) {
        return AgentResponse.from(require(agentId));
    }

    public AgentResponse update(Long agentId, UpdateAgentRequest request) {
        Agent agent = require(agentId);
        if (request.displayName() != null) {
            if (request.displayName().isBlank()) {
                throw new BusinessRuleException("displayName must not be blank");
            }
            agent.rename(request.displayName().strip());
        }
        if (request.role() != null) {
            agent.changeRole(request.role());
        }
        if (Boolean.TRUE.equals(request.removeFromTeam())) {
            if (request.teamId() != null) {
                throw new BusinessRuleException("Use either teamId or removeFromTeam, not both");
            }
            agent.moveToTeam(null);
        } else if (request.teamId() != null) {
            agent.moveToTeam(teamService.require(request.teamId()));
        }
        if (request.maxOpenTickets() != null) {
            agent.changeCapacity(request.maxOpenTickets());
        }
        if (request.active() != null) {
            agent.setActive(request.active());
        }
        return AgentResponse.from(agent);
    }

    @Transactional(readOnly = true)
    public Agent require(Long agentId) {
        return agents.findById(agentId).orElseThrow(() -> new NotFoundException("Agent", agentId));
    }

    /** Loads an agent who is allowed to act on tickets. */
    @Transactional(readOnly = true)
    public Agent requireActive(Long agentId) {
        Agent agent = require(agentId);
        if (!agent.isActive()) {
            throw new BusinessRuleException("Agent " + agent.getDisplayName() + " is deactivated");
        }
        return agent;
    }
}
