package io.github.pati97084.helpdesk.team;

import java.time.Instant;

public record TeamResponse(Long id, String name, String description, Instant createdAt) {

    public static TeamResponse from(Team team) {
        return new TeamResponse(team.getId(), team.getName(), team.getDescription(), team.getCreatedAt());
    }
}
