package io.github.pati97084.helpdesk.team;

import io.github.pati97084.helpdesk.common.ConflictException;
import io.github.pati97084.helpdesk.common.NotFoundException;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TeamService {

    private final TeamRepository teams;
    private final Clock clock;

    public TeamService(TeamRepository teams, Clock clock) {
        this.teams = teams;
        this.clock = clock;
    }

    public TeamResponse create(CreateTeamRequest request) {
        String name = request.name().strip();
        if (teams.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Team '" + name + "' already exists");
        }
        String description = request.description() == null || request.description().isBlank()
                ? null
                : request.description().strip();
        return TeamResponse.from(teams.save(new Team(name, description, clock.instant())));
    }

    @Transactional(readOnly = true)
    public List<TeamResponse> list() {
        return teams.findAllByOrderByNameAsc().stream().map(TeamResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public Team require(Long teamId) {
        return teams.findById(teamId).orElseThrow(() -> new NotFoundException("Team", teamId));
    }
}
