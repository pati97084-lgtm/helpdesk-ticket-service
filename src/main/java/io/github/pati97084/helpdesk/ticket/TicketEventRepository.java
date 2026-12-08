package io.github.pati97084.helpdesk.ticket;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketEventRepository extends JpaRepository<TicketEvent, Long> {

    List<TicketEvent> findByTicketIdOrderByOccurredAtAscIdAsc(Long ticketId);

    boolean existsByTicketIdAndType(Long ticketId, TicketEventType type);
}
