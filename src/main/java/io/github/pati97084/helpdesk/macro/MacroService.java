package io.github.pati97084.helpdesk.macro;

import io.github.pati97084.helpdesk.agent.Agent;
import io.github.pati97084.helpdesk.agent.AgentService;
import io.github.pati97084.helpdesk.common.BusinessRuleException;
import io.github.pati97084.helpdesk.common.ConflictException;
import io.github.pati97084.helpdesk.common.NotFoundException;
import io.github.pati97084.helpdesk.config.HelpdeskProperties;
import io.github.pati97084.helpdesk.ticket.AuthorType;
import io.github.pati97084.helpdesk.ticket.Ticket;
import io.github.pati97084.helpdesk.ticket.TicketEvent;
import io.github.pati97084.helpdesk.ticket.TicketEventRepository;
import io.github.pati97084.helpdesk.ticket.TicketEventType;
import io.github.pati97084.helpdesk.ticket.TicketReference;
import io.github.pati97084.helpdesk.ticket.TicketRepository;
import io.github.pati97084.helpdesk.ticket.TicketService;
import io.github.pati97084.helpdesk.ticket.TicketStatus;
import io.github.pati97084.helpdesk.ticket.dto.CommentRequest;
import io.github.pati97084.helpdesk.ticket.dto.StatusChangeRequest;
import io.github.pati97084.helpdesk.ticket.dto.TicketResponse;
import io.github.pati97084.helpdesk.ticket.dto.UpdateTicketRequest;
import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Macros are applied through the normal ticket operations, so first-response tracking,
 * auto-claiming, workflow rules and the audit trail all behave exactly as if the agent
 * had done each step by hand. Everything happens in one transaction: if any step is not
 * allowed, nothing is changed.
 */
@Service
@Transactional
public class MacroService {

    static final Set<TicketStatus> ALLOWED_TARGETS =
            EnumSet.of(TicketStatus.OPEN, TicketStatus.PENDING, TicketStatus.ON_HOLD, TicketStatus.RESOLVED);

    private final MacroRepository macros;
    private final TicketService ticketService;
    private final AgentService agentService;
    private final TicketRepository tickets;
    private final TicketEventRepository events;
    private final HelpdeskProperties properties;
    private final Clock clock;

    public MacroService(MacroRepository macros, TicketService ticketService, AgentService agentService,
                        TicketRepository tickets, TicketEventRepository events, HelpdeskProperties properties,
                        Clock clock) {
        this.macros = macros;
        this.ticketService = ticketService;
        this.agentService = agentService;
        this.tickets = tickets;
        this.events = events;
        this.properties = properties;
        this.clock = clock;
    }

    public MacroResponse create(CreateMacroRequest request) {
        String name = request.name().strip();
        if (macros.existsByNameIgnoreCase(name)) {
            throw new ConflictException("A macro called '" + name + "' already exists");
        }
        MacroTemplate.validate(request.body());
        if (request.setStatus() != null && !ALLOWED_TARGETS.contains(request.setStatus())) {
            throw new BusinessRuleException("Macros can only move tickets to OPEN, PENDING, ON_HOLD or RESOLVED");
        }
        Macro macro = new Macro(name, request.body().strip(), request.setStatus(), normalizeTags(request.addTags()),
                clock.instant());
        return MacroResponse.from(macros.save(macro));
    }

    @Transactional(readOnly = true)
    public List<MacroResponse> listActive() {
        return macros.findByActiveTrueOrderByNameAsc().stream().map(MacroResponse::from).toList();
    }

    public MacroResponse deactivate(Long macroId) {
        Macro macro = require(macroId);
        macro.deactivate(clock.instant());
        return MacroResponse.from(macro);
    }

    public TicketResponse apply(String reference, Long macroId, ApplyMacroRequest request) {
        Macro macro = require(macroId);
        if (!macro.isActive()) {
            throw new BusinessRuleException("Macro '" + macro.getName() + "' is no longer active");
        }
        Agent agent = agentService.requireActive(request.agentId());
        TicketResponse ticket = ticketService.get(reference);

        String reply = MacroTemplate.render(macro.getBody(), Map.of(
                "customer.name", ticket.customerName(),
                "customer.firstName", firstName(ticket.customerName()),
                "ticket.reference", ticket.reference(),
                "ticket.subject", ticket.subject(),
                "agent.name", agent.getDisplayName()));
        ticketService.addComment(reference, new CommentRequest(AuthorType.AGENT, agent.getId(), null, reply, false));

        if (!macro.tags().isEmpty()) {
            TreeSet<String> tags = new TreeSet<>(ticket.tags());
            tags.addAll(macro.tags());
            ticketService.update(reference, new UpdateTicketRequest(agent.getId(), null, null, null, List.copyOf(tags)));
        }
        TicketStatus target = macro.getSetStatus();
        if (target != null && ticketService.get(reference).status() != target) {
            ticketService.changeStatus(reference, new StatusChangeRequest(target, agent.getId(), null));
        }
        recordApplied(reference, macro, agent);
        return ticketService.get(reference);
    }

    private void recordApplied(String reference, Macro macro, Agent agent) {
        long ticketId = TicketReference.parse(properties.ticketPrefix(), reference);
        Ticket ticket = tickets.findById(ticketId).orElseThrow(() -> new NotFoundException("Ticket", reference));
        events.save(new TicketEvent(ticket, TicketEventType.MACRO_APPLIED, null, macro.getName(), agent,
                clock.instant()));
    }

    private Macro require(Long macroId) {
        return macros.findById(macroId).orElseThrow(() -> new NotFoundException("Macro", macroId));
    }

    static String firstName(String fullName) {
        String trimmed = fullName == null ? "" : fullName.strip();
        int space = trimmed.indexOf(' ');
        return space < 0 ? trimmed : trimmed.substring(0, space);
    }

    private static List<String> normalizeTags(List<String> tags) {
        if (tags == null) {
            return List.of();
        }
        TreeSet<String> normalized = new TreeSet<>();
        for (String tag : tags) {
            if (tag == null || tag.isBlank()) {
                continue;
            }
            String value = tag.strip().toLowerCase(Locale.ROOT);
            if (value.length() > 40 || value.contains(",")) {
                throw new BusinessRuleException("Tags must be at most 40 characters and cannot contain commas");
            }
            normalized.add(value);
        }
        return List.copyOf(normalized);
    }
}
