package io.github.pati97084.helpdesk.agent;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AgentRepository extends JpaRepository<Agent, Long> {

    boolean existsByEmailIgnoreCase(String email);

    List<Agent> findAllByOrderByDisplayNameAsc();

    List<Agent> findByTeamIdOrderByDisplayNameAsc(Long teamId);

    List<Agent> findByTeamIdAndActiveTrue(Long teamId);
}
