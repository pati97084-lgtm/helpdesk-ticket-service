package io.github.pati97084.helpdesk.ticket;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketRepository extends JpaRepository<Ticket, Long>, JpaSpecificationExecutor<Ticket> {

    long countByAssigneeIdAndStatusIn(Long agentId, Collection<TicketStatus> statuses);

    /** {@code [agentId, ticketCount]} for the given agents; agents without tickets are absent. */
    @Query("""
            select t.assignee.id, count(t) from Ticket t
             where t.assignee.id in :agentIds and t.status in :statuses
             group by t.assignee.id
            """)
    List<Object[]> countByAssignee(@Param("agentIds") Collection<Long> agentIds,
                                   @Param("statuses") Collection<TicketStatus> statuses);
}
