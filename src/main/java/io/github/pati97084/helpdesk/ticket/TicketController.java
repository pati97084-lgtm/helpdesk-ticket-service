package io.github.pati97084.helpdesk.ticket;

import io.github.pati97084.helpdesk.common.PageResponse;
import io.github.pati97084.helpdesk.ticket.dto.AssignmentRequest;
import io.github.pati97084.helpdesk.ticket.dto.CommentRequest;
import io.github.pati97084.helpdesk.ticket.dto.CommentResponse;
import io.github.pati97084.helpdesk.ticket.dto.CreateTicketRequest;
import io.github.pati97084.helpdesk.ticket.dto.EventResponse;
import io.github.pati97084.helpdesk.ticket.dto.StatusChangeRequest;
import io.github.pati97084.helpdesk.ticket.dto.TicketResponse;
import io.github.pati97084.helpdesk.ticket.dto.UpdateTicketRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Ticket endpoints. Tickets are addressed by reference ({@code HD-1042}) or by number.
 */
@RestController
@RequestMapping("/api/tickets")
@Tag(name = "Tickets")
public class TicketController {

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @PostMapping
    @Operation(summary = "Open a ticket")
    public ResponseEntity<TicketResponse> create(@Valid @RequestBody CreateTicketRequest request) {
        TicketResponse ticket = ticketService.create(request);
        return ResponseEntity.created(URI.create("/api/tickets/" + ticket.reference())).body(ticket);
    }

    @GetMapping
    @Operation(summary = "Search tickets")
    public PageResponse<TicketResponse> search(
            @ModelAttribute TicketSearchCriteria criteria,
            @RequestParam(defaultValue = "NEWEST") TicketSort sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ticketService.search(criteria, sort, page, size);
    }

    @GetMapping("/{reference}")
    @Operation(summary = "Get a ticket with its SLA status")
    public TicketResponse get(@PathVariable String reference) {
        return ticketService.get(reference);
    }

    @PatchMapping("/{reference}")
    @Operation(summary = "Change subject, priority, team or tags")
    public TicketResponse update(@PathVariable String reference, @Valid @RequestBody UpdateTicketRequest request) {
        return ticketService.update(reference, request);
    }

    @PostMapping("/{reference}/status")
    @Operation(summary = "Move the ticket to another status")
    public TicketResponse changeStatus(@PathVariable String reference,
                                       @Valid @RequestBody StatusChangeRequest request) {
        return ticketService.changeStatus(reference, request);
    }

    @PutMapping("/{reference}/assignee")
    @Operation(summary = "Assign to an agent, or automatically within the ticket's team")
    public TicketResponse assign(@PathVariable String reference, @RequestBody AssignmentRequest request) {
        return ticketService.assign(reference, request);
    }

    @DeleteMapping("/{reference}/assignee")
    @Operation(summary = "Return the ticket to the team queue")
    public TicketResponse unassign(@PathVariable String reference, @RequestParam Long actorAgentId) {
        return ticketService.unassign(reference, actorAgentId);
    }

    @PostMapping("/{reference}/comments")
    @Operation(summary = "Reply to the ticket or add an internal note")
    public ResponseEntity<CommentResponse> addComment(@PathVariable String reference,
                                                      @Valid @RequestBody CommentRequest request) {
        CommentResponse comment = ticketService.addComment(reference, request);
        return ResponseEntity.status(201).body(comment);
    }

    @GetMapping("/{reference}/comments")
    @Operation(summary = "Conversation, oldest first; internal notes only when requested")
    public List<CommentResponse> comments(@PathVariable String reference,
                                          @RequestParam(defaultValue = "false") boolean includeInternal) {
        return ticketService.comments(reference, includeInternal);
    }

    @GetMapping("/{reference}/events")
    @Operation(summary = "Audit trail of every change to the ticket")
    public List<EventResponse> history(@PathVariable String reference) {
        return ticketService.history(reference);
    }
}
