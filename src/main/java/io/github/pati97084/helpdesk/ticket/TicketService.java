package io.github.pati97084.helpdesk.ticket;

import io.github.pati97084.helpdesk.agent.Agent;
import io.github.pati97084.helpdesk.agent.AgentService;
import io.github.pati97084.helpdesk.common.BusinessRuleException;
import io.github.pati97084.helpdesk.common.NotFoundException;
import io.github.pati97084.helpdesk.common.PageResponse;
import io.github.pati97084.helpdesk.config.HelpdeskProperties;
import io.github.pati97084.helpdesk.customer.Customer;
import io.github.pati97084.helpdesk.customer.CustomerService;
import io.github.pati97084.helpdesk.sla.BusinessCalendar;
import io.github.pati97084.helpdesk.sla.SlaPolicy;
import io.github.pati97084.helpdesk.team.Team;
import io.github.pati97084.helpdesk.team.TeamService;
import io.github.pati97084.helpdesk.ticket.dto.AssignmentRequest;
import io.github.pati97084.helpdesk.ticket.dto.CommentRequest;
import io.github.pati97084.helpdesk.ticket.dto.CommentResponse;
import io.github.pati97084.helpdesk.ticket.dto.CreateTicketRequest;
import io.github.pati97084.helpdesk.ticket.dto.EventResponse;
import io.github.pati97084.helpdesk.ticket.dto.StatusChangeRequest;
import io.github.pati97084.helpdesk.ticket.dto.TicketResponse;
import io.github.pati97084.helpdesk.ticket.dto.UpdateTicketRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ticket workflow. Every change is recorded as a {@link TicketEvent} so the history of a
 * ticket can be replayed for audits and SLA disputes.
 */
@Service
@Transactional
public class TicketService {

    static final int MAX_TAGS = 10;
    static final int MAX_TAG_LENGTH = 40;
    static final int MAX_PAGE_SIZE = 100;

    private final TicketRepository tickets;
    private final TicketCommentRepository comments;
    private final TicketEventRepository events;
    private final CustomerService customerService;
    private final TeamService teamService;
    private final AgentService agentService;
    private final AssignmentService assignmentService;
    private final SlaPolicy slaPolicy;
    private final BusinessCalendar calendar;
    private final HelpdeskProperties properties;
    private final TicketMapper mapper;
    private final Clock clock;

    public TicketService(TicketRepository tickets, TicketCommentRepository comments, TicketEventRepository events,
                         CustomerService customerService, TeamService teamService, AgentService agentService,
                         AssignmentService assignmentService, SlaPolicy slaPolicy, BusinessCalendar calendar,
                         HelpdeskProperties properties, TicketMapper mapper, Clock clock) {
        this.tickets = tickets;
        this.comments = comments;
        this.events = events;
        this.customerService = customerService;
        this.teamService = teamService;
        this.agentService = agentService;
        this.assignmentService = assignmentService;
        this.slaPolicy = slaPolicy;
        this.calendar = calendar;
        this.properties = properties;
        this.mapper = mapper;
        this.clock = clock;
    }

    // ---- create and read ----

    public TicketResponse create(CreateTicketRequest request) {
        Instant now = clock.instant();
        Customer customer = resolveCustomer(request);
        Team team = request.teamId() == null ? null : teamService.require(request.teamId());
        TicketPriority priority = request.priority() == null ? TicketPriority.NORMAL : request.priority();

        Ticket ticket = new Ticket(request.subject().strip(), request.description().strip(), priority,
                request.channel(), customer, team, slaPolicy.targetFor(priority), calendar, now);
        ticket.replaceTags(normalizeTags(request.tags()), now);
        tickets.save(ticket);
        record(ticket, TicketEventType.CREATED, null, priority, null, now);

        if (team != null && properties.autoAssign()) {
            assignmentService.pickAgent(team).ifPresent(agent -> assign(ticket, agent, null, now));
        }
        return mapper.toResponse(ticket);
    }

    @Transactional(readOnly = true)
    public TicketResponse get(String reference) {
        return mapper.toResponse(require(reference));
    }

    @Transactional(readOnly = true)
    public PageResponse<TicketResponse> search(TicketSearchCriteria criteria, TicketSort sort, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), sort.sort());
        return PageResponse.from(tickets.findAll(TicketSpecifications.matching(criteria), pageable),
                mapper::toResponse);
    }

    // ---- changes ----

    public TicketResponse update(String reference, UpdateTicketRequest request) {
        Ticket ticket = require(reference);
        Agent actor = agentService.requireActive(request.actorAgentId());
        Instant now = clock.instant();

        if (request.subject() != null && !request.subject().strip().equals(ticket.getSubject())) {
            String previous = ticket.getSubject();
            ticket.changeSubject(request.subject().strip(), now);
            record(ticket, TicketEventType.SUBJECT_CHANGED, previous, ticket.getSubject(), actor, now);
        }
        if (request.priority() != null && request.priority() != ticket.getPriority()) {
            TicketPriority previous = ticket.getPriority();
            ticket.changePriority(request.priority(), slaPolicy.targetFor(request.priority()), calendar, now);
            record(ticket, TicketEventType.PRIORITY_CHANGED, previous, request.priority(), actor, now);
        }
        if (request.teamId() != null && (ticket.getTeam() == null || !ticket.getTeam().getId().equals(request.teamId()))) {
            moveToTeam(ticket, teamService.require(request.teamId()), actor, now);
        }
        if (request.tags() != null) {
            List<String> newTags = normalizeTags(request.tags());
            List<String> oldTags = ticket.getTags().stream().sorted().toList();
            if (!newTags.equals(oldTags)) {
                ticket.replaceTags(newTags, now);
                record(ticket, TicketEventType.TAGS_CHANGED, String.join(",", oldTags), String.join(",", newTags),
                        actor, now);
            }
        }
        return mapper.toResponse(ticket);
    }

    public TicketResponse changeStatus(String reference, StatusChangeRequest request) {
        Ticket ticket = require(reference);
        Agent agent = agentService.requireActive(request.agentId());
        Instant now = clock.instant();
        TicketStatus target = request.status();

        if (target == TicketStatus.RESOLVED && !ticket.isAssigned()) {
            throw new BusinessRuleException("Assign the ticket before resolving it");
        }
        if (target == TicketStatus.CLOSED && ticket.getStatus() != TicketStatus.RESOLVED
                && !agent.getRole().canManageAssignments()) {
            throw new BusinessRuleException("Only leads and admins can close a ticket that has not been resolved");
        }

        transition(ticket, target, agent, now);
        if (request.note() != null && !request.note().isBlank()) {
            comments.save(TicketComment.byAgent(ticket, agent, request.note().strip(), true, now));
        }
        return mapper.toResponse(ticket);
    }

    public TicketResponse assign(String reference, AssignmentRequest request) {
        Ticket ticket = require(reference);
        Agent actor = request.actorAgentId() == null ? null : agentService.requireActive(request.actorAgentId());
        Instant now = clock.instant();

        Agent agent;
        if (Boolean.TRUE.equals(request.auto())) {
            Team team = ticket.getTeam();
            if (team == null) {
                throw new BusinessRuleException("Automatic assignment needs the ticket to belong to a team");
            }
            agent = assignmentService.pickAgent(team).orElseThrow(() -> new BusinessRuleException(
                    "No active agent in team " + team.getName() + " has capacity for another ticket"));
        } else {
            if (request.agentId() == null) {
                throw new BusinessRuleException("agentId is required unless auto is true");
            }
            agent = agentService.requireActive(request.agentId());
            if (ticket.getTeam() != null && !agent.belongsTo(ticket.getTeam())) {
                throw new BusinessRuleException(agent.getDisplayName() + " is not a member of team "
                        + ticket.getTeam().getName());
            }
        }

        if (ticket.isAssigned() && ticket.getAssignee().getId().equals(agent.getId())) {
            return mapper.toResponse(ticket);
        }
        if (ticket.isAssigned() && actor != null && !actor.getRole().canManageAssignments()
                && !actor.getId().equals(ticket.getAssignee().getId())) {
            throw new BusinessRuleException("Only leads and admins can take a ticket away from another agent");
        }
        assign(ticket, agent, actor, now);
        return mapper.toResponse(ticket);
    }

    public TicketResponse unassign(String reference, Long actorAgentId) {
        Ticket ticket = require(reference);
        Agent actor = agentService.requireActive(actorAgentId);
        if (!ticket.isAssigned()) {
            return mapper.toResponse(ticket);
        }
        Instant now = clock.instant();
        String previous = ticket.getAssignee().getDisplayName();
        ticket.unassign(now);
        record(ticket, TicketEventType.UNASSIGNED, previous, null, actor, now);
        return mapper.toResponse(ticket);
    }

    // ---- conversation ----

    /**
     * Adds a reply or note. A public agent reply counts as the first response, opens a
     * new ticket and claims it if nobody owns it yet. A customer reply reopens tickets
     * that were waiting on them or already resolved.
     */
    public CommentResponse addComment(String reference, CommentRequest request) {
        Ticket ticket = require(reference);
        if (ticket.getStatus() == TicketStatus.CLOSED) {
            throw new BusinessRuleException("This ticket is closed; please open a new ticket");
        }
        Instant now = clock.instant();
        TicketComment comment = switch (request.authorType()) {
            case AGENT -> agentComment(ticket, request, now);
            case CUSTOMER -> customerComment(ticket, request, now);
            case SYSTEM -> throw new BusinessRuleException("System comments cannot be added through the API");
        };
        comments.save(comment);
        record(ticket, TicketEventType.COMMENT_ADDED, null, comment.isInternal() ? "internal" : "public",
                comment.getAgent(), now);
        return CommentResponse.from(comment);
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> comments(String reference, boolean includeInternal) {
        Long ticketId = require(reference).getId();
        List<TicketComment> result = includeInternal
                ? comments.findByTicketIdOrderByCreatedAtAscIdAsc(ticketId)
                : comments.findByTicketIdAndInternalFalseOrderByCreatedAtAscIdAsc(ticketId);
        return result.stream().map(CommentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<EventResponse> history(String reference) {
        return events.findByTicketIdOrderByOccurredAtAscIdAsc(require(reference).getId()).stream()
                .map(EventResponse::from)
                .toList();
    }

    // ---- helpers ----

    private TicketComment agentComment(Ticket ticket, CommentRequest request, Instant now) {
        if (request.agentId() == null) {
            throw new BusinessRuleException("agentId is required for agent comments");
        }
        Agent agent = agentService.requireActive(request.agentId());
        if (request.internal()) {
            ticket.touch(now);
        } else {
            ticket.recordFirstResponse(now);
            boolean canClaim = ticket.getTeam() == null || agent.belongsTo(ticket.getTeam());
            if (!ticket.isAssigned() && canClaim) {
                assign(ticket, agent, agent, now);
            }
            if (ticket.getStatus() == TicketStatus.NEW) {
                transition(ticket, TicketStatus.OPEN, agent, now);
            }
        }
        return TicketComment.byAgent(ticket, agent, request.body().strip(), request.internal(), now);
    }

    private TicketComment customerComment(Ticket ticket, CommentRequest request, Instant now) {
        if (request.internal()) {
            throw new BusinessRuleException("Customers cannot add internal notes");
        }
        Customer customer = request.customerId() == null
                ? ticket.getCustomer()
                : customerService.require(request.customerId());
        if (!customer.getId().equals(ticket.getCustomer().getId())) {
            throw new BusinessRuleException("Only the customer who raised the ticket can reply as the customer");
        }
        if (ticket.getStatus() == TicketStatus.PENDING || ticket.getStatus() == TicketStatus.RESOLVED) {
            transition(ticket, TicketStatus.OPEN, null, now);
        } else {
            ticket.touch(now);
        }
        return TicketComment.byCustomer(ticket, customer, request.body().strip(), now);
    }

    private void transition(Ticket ticket, TicketStatus target, Agent actor, Instant now) {
        TicketStatus previous = ticket.getStatus();
        ticket.changeStatus(target, slaPolicy.targetFor(ticket.getPriority()), calendar, now);
        record(ticket, TicketEventType.STATUS_CHANGED, previous, target, actor, now);
    }

    private void assign(Ticket ticket, Agent agent, Agent actor, Instant now) {
        String previous = ticket.isAssigned() ? ticket.getAssignee().getDisplayName() : null;
        ticket.assignTo(agent, now);
        agent.recordAssignment(now);
        record(ticket, TicketEventType.ASSIGNED, previous, agent.getDisplayName(), actor, now);
    }

    private void moveToTeam(Ticket ticket, Team team, Agent actor, Instant now) {
        String previous = ticket.getTeam() == null ? null : ticket.getTeam().getName();
        ticket.moveToTeam(team, now);
        record(ticket, TicketEventType.TEAM_CHANGED, previous, team.getName(), actor, now);

        if (ticket.isAssigned() && !ticket.getAssignee().belongsTo(team)) {
            String previousAssignee = ticket.getAssignee().getDisplayName();
            ticket.unassign(now);
            record(ticket, TicketEventType.UNASSIGNED, previousAssignee, null, actor, now);
        }
    }

    private Customer resolveCustomer(CreateTicketRequest request) {
        if (request.customerId() != null) {
            return customerService.require(request.customerId());
        }
        if (request.customer() != null) {
            return customerService.findOrCreate(request.customer().email(), request.customer().name(),
                    request.customer().organization());
        }
        throw new BusinessRuleException("Either customerId or customer details are required");
    }

    private void record(Ticket ticket, TicketEventType type, Object oldValue, Object newValue, Agent actor,
                        Instant now) {
        events.save(new TicketEvent(ticket, type, oldValue, newValue, actor, now));
    }

    Ticket require(String reference) {
        long id = TicketReference.parse(properties.ticketPrefix(), reference);
        return tickets.findById(id).orElseThrow(() -> new NotFoundException("Ticket", reference));
    }

    static List<String> normalizeTags(Collection<String> tags) {
        if (tags == null) {
            return List.of();
        }
        TreeSet<String> normalized = new TreeSet<>();
        for (String tag : tags) {
            if (tag == null || tag.isBlank()) {
                continue;
            }
            String value = tag.strip().toLowerCase(Locale.ROOT);
            if (value.length() > MAX_TAG_LENGTH) {
                throw new BusinessRuleException("Tags must be at most " + MAX_TAG_LENGTH + " characters");
            }
            normalized.add(value);
        }
        if (normalized.size() > MAX_TAGS) {
            throw new BusinessRuleException("A ticket can have at most " + MAX_TAGS + " tags");
        }
        return List.copyOf(normalized);
    }
}
