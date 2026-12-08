package io.github.pati97084.helpdesk.ticket;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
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

    // ---- SLA sweep ----

    @Query("""
            select t from Ticket t
             where t.status in :statuses
               and t.firstRespondedAt is null
               and t.firstResponseBreached = false
               and t.firstResponseDueAt < :now
             order by t.firstResponseDueAt
            """)
    List<Ticket> findOverdueFirstResponses(@Param("statuses") Collection<TicketStatus> statuses,
                                           @Param("now") Instant now, Pageable pageable);

    @Query("""
            select t from Ticket t
             where t.status in :statuses
               and t.resolutionBreached = false
               and t.resolutionDueAt < :now
             order by t.resolutionDueAt
            """)
    List<Ticket> findOverdueResolutions(@Param("statuses") Collection<TicketStatus> statuses,
                                        @Param("now") Instant now, Pageable pageable);

    List<Ticket> findByStatusAndResolvedAtBeforeOrderByResolvedAtAsc(TicketStatus status, Instant cutoff,
                                                                    Pageable pageable);

    // ---- reporting ----

    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(Instant from, Instant to);

    long countByResolvedAtGreaterThanEqualAndResolvedAtLessThan(Instant from, Instant to);

    long countByResolvedAtGreaterThanEqualAndResolvedAtLessThanAndResolutionBreachedTrue(Instant from, Instant to);

    @Query("select t.status, count(t) from Ticket t where t.status in :statuses group by t.status")
    List<Object[]> countByStatus(@Param("statuses") Collection<TicketStatus> statuses);

    @Query("select t.priority, count(t) from Ticket t where t.status in :statuses group by t.priority")
    List<Object[]> countByPriority(@Param("statuses") Collection<TicketStatus> statuses);

    /** {@code [createdAt, firstRespondedAt, firstResponseBreached]} for tickets created in the period. */
    @Query("""
            select t.createdAt, t.firstRespondedAt, t.firstResponseBreached from Ticket t
             where t.createdAt >= :from and t.createdAt < :to
               and t.firstRespondedAt is not null
            """)
    List<Object[]> firstResponseSamples(@Param("from") Instant from, @Param("to") Instant to);

    @Query("""
            select t.assignee.id, count(t) from Ticket t
             where t.assignee is not null and t.status in :statuses
             group by t.assignee.id
            """)
    List<Object[]> activeCountsByAssignee(@Param("statuses") Collection<TicketStatus> statuses);

    @Query("""
            select t.assignee.id, count(t) from Ticket t
             where t.assignee is not null
               and t.resolvedAt >= :from and t.resolvedAt < :to
             group by t.assignee.id
            """)
    List<Object[]> resolvedCountsByAssignee(@Param("from") Instant from, @Param("to") Instant to);
}
