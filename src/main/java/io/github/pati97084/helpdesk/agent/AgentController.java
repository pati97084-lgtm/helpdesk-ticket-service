package io.github.pati97084.helpdesk.agent;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/agents")
@Tag(name = "Agents")
public class AgentController {

    private final AgentService agentService;

    public AgentController(AgentService agentService) {
        this.agentService = agentService;
    }

    @PostMapping
    @Operation(summary = "Add an agent")
    public ResponseEntity<AgentResponse> create(@Valid @RequestBody CreateAgentRequest request) {
        AgentResponse agent = agentService.create(request);
        return ResponseEntity.created(URI.create("/api/agents/" + agent.id())).body(agent);
    }

    @GetMapping
    @Operation(summary = "List agents, optionally for one team")
    public List<AgentResponse> list(@RequestParam(required = false) Long teamId) {
        return agentService.list(teamId);
    }

    @GetMapping("/{agentId}")
    @Operation(summary = "Get an agent")
    public AgentResponse get(@PathVariable Long agentId) {
        return agentService.get(agentId);
    }

    @PatchMapping("/{agentId}")
    @Operation(summary = "Change an agent's name, role, team, capacity or active flag")
    public AgentResponse update(@PathVariable Long agentId, @Valid @RequestBody UpdateAgentRequest request) {
        return agentService.update(agentId, request);
    }
}
