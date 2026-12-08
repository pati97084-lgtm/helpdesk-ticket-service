package io.github.pati97084.helpdesk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.pati97084.helpdesk.agent.AgentRole;
import io.github.pati97084.helpdesk.agent.AgentService;
import io.github.pati97084.helpdesk.agent.CreateAgentRequest;
import io.github.pati97084.helpdesk.common.BusinessRuleException;
import io.github.pati97084.helpdesk.customer.CreateCustomerRequest;
import io.github.pati97084.helpdesk.customer.CustomerService;
import io.github.pati97084.helpdesk.report.AgentWorkload;
import io.github.pati97084.helpdesk.report.ReportService;
import io.github.pati97084.helpdesk.report.SummaryReport;
import io.github.pati97084.helpdesk.sla.SlaMonitor;
import io.github.pati97084.helpdesk.sla.SweepResult;
import io.github.pati97084.helpdesk.support.MutableClock;
import io.github.pati97084.helpdesk.support.TestClockConfig;
import io.github.pati97084.helpdesk.team.CreateTeamRequest;
import io.github.pati97084.helpdesk.team.TeamService;
import io.github.pati97084.helpdesk.ticket.AuthorType;
import io.github.pati97084.helpdesk.ticket.TicketChannel;
import io.github.pati97084.helpdesk.ticket.TicketEventType;
import io.github.pati97084.helpdesk.ticket.TicketPriority;
import io.github.pati97084.helpdesk.ticket.TicketSearchCriteria;
import io.github.pati97084.helpdesk.ticket.TicketService;
import io.github.pati97084.helpdesk.ticket.TicketSort;
import io.github.pati97084.helpdesk.ticket.TicketStatus;
import io.github.pati97084.helpdesk.ticket.dto.AssignmentRequest;
import io.github.pati97084.helpdesk.ticket.dto.CommentRequest;
import io.github.pati97084.helpdesk.ticket.dto.CreateTicketRequest;
import io.github.pati97084.helpdesk.ticket.dto.EventResponse;
import io.github.pati97084.helpdesk.ticket.dto.StatusChangeRequest;
import io.github.pati97084.helpdesk.ticket.dto.TicketResponse;
import io.github.pati97084.helpdesk.ticket.dto.UpdateTicketRequest;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service-level scenarios on the real schema. Each test runs in a transaction that is
 * rolled back, and time is driven by {@link MutableClock}. The desk works Monday to
 * Friday, 09:00-17:00 London time.
 */
@SpringBootTest(properties = "helpdesk.scheduling.enabled=false")
@Import(TestClockConfig.class)
@Transactional
class TicketWorkflowIntegrationTest {

    @Autowired
    private TicketService ticketService;
    @Autowired
    private TeamService teamService;
    @Autowired
    private AgentService agentService;
    @Autowired
    private CustomerService customerService;
    @Autowired
    private SlaMonitor slaMonitor;
    @Autowired
    private ReportService reportService;
    @Autowired
    private MutableClock clock;

    private Long supportTeam;
    private Long alice;
    private Long bob;
    private Long lena;
    private Long dana;

    @BeforeEach
    void setUp() {
        clock.set(TestClockConfig.MONDAY_10AM);
        supportTeam = teamService.create(new CreateTeamRequest("Support", "First line")).id();
        alice = agentService.create(new CreateAgentRequest("alice@desk.test", "Alice", AgentRole.AGENT, supportTeam, 2)).id();
        bob = agentService.create(new CreateAgentRequest("bob@desk.test", "Bob", AgentRole.AGENT, supportTeam, 2)).id();
        lena = agentService.create(new CreateAgentRequest("lena@desk.test", "Lena", AgentRole.LEAD, null, 10)).id();
        dana = customerService.create(new CreateCustomerRequest("dana@example.com", "Dana", "Acme")).id();
    }

    @Test
    void newTicketsGoToTheLeastBusyAgentWithCapacity() {
        TicketResponse first = open("Cannot log in", TicketPriority.NORMAL);
        clock.advance(Duration.ofMinutes(1));
        TicketResponse second = open("Invoice is wrong", TicketPriority.NORMAL);
        clock.advance(Duration.ofMinutes(1));
        TicketResponse third = open("Export fails", TicketPriority.NORMAL);
        clock.advance(Duration.ofMinutes(1));
        TicketResponse fourth = open("Slow dashboard", TicketPriority.NORMAL);
        TicketResponse fifth = open("Typo on pricing page", TicketPriority.LOW);

        assertThat(first.assigneeName()).isEqualTo("Alice");
        assertThat(second.assigneeName()).isEqualTo("Bob");
        // Equal load: whoever was assigned longest ago goes next.
        assertThat(third.assigneeName()).isEqualTo("Alice");
        assertThat(fourth.assigneeName()).isEqualTo("Bob");
        // Both agents are at their capacity of 2.
        assertThat(fifth.assigneeId()).isNull();

        assertThat(first.reference()).isEqualTo("HD-" + first.id());
        assertThat(first.tags()).containsExactly("billing", "vip");
        assertThat(first.status()).isEqualTo(TicketStatus.NEW);
    }

    @Test
    void publicAgentReplyIsTheFirstResponseAndOpensTheTicket() {
        TicketResponse ticket = open("Cannot log in", TicketPriority.NORMAL);
        assertThat(ticket.sla().firstResponseDueAt()).isEqualTo(Instant.parse("2027-03-01T14:00:00Z"));

        clock.advance(Duration.ofMinutes(30));
        ticketService.addComment(ticket.reference(),
                new CommentRequest(AuthorType.AGENT, alice, null, "Checking the auth logs", true));
        assertThat(ticketService.get(ticket.reference()).sla().firstRespondedAt()).isNull();

        clock.advance(Duration.ofMinutes(60));
        ticketService.addComment(ticket.reference(),
                new CommentRequest(AuthorType.AGENT, alice, null, "Please try resetting your password again", false));

        TicketResponse updated = ticketService.get(ticket.reference());
        assertThat(updated.status()).isEqualTo(TicketStatus.OPEN);
        assertThat(updated.sla().firstRespondedAt()).isEqualTo(Instant.parse("2027-03-01T11:30:00Z"));
        assertThat(updated.sla().firstResponseBreached()).isFalse();
        assertThat(ticketService.comments(ticket.reference(), false)).hasSize(1);
        assertThat(ticketService.comments(ticket.reference(), true)).hasSize(2);
        assertThat(ticketService.history(ticket.reference()).stream().map(EventResponse::type))
                .containsExactly(TicketEventType.CREATED, TicketEventType.ASSIGNED, TicketEventType.COMMENT_ADDED,
                        TicketEventType.STATUS_CHANGED, TicketEventType.COMMENT_ADDED);
    }

    @Test
    void waitingOnTheCustomerPausesTheResolutionClockUntilTheyReply() {
        TicketResponse ticket = open("Refund not received", TicketPriority.NORMAL);
        clock.set("2027-03-01T10:30:00Z");
        ticketService.addComment(ticket.reference(),
                new CommentRequest(AuthorType.AGENT, alice, null, "Which order is this about?", false));
        clock.set("2027-03-01T11:00:00Z");
        ticketService.changeStatus(ticket.reference(),
                new StatusChangeRequest(TicketStatus.PENDING, alice, "Asked for the order number"));

        assertThat(ticketService.get(ticket.reference()).sla().paused()).isTrue();

        clock.set("2027-03-02T11:00:00Z");
        ticketService.addComment(ticket.reference(),
                new CommentRequest(AuthorType.CUSTOMER, null, dana, "Order 88231", false));

        TicketResponse resumed = ticketService.get(ticket.reference());
        assertThat(resumed.status()).isEqualTo(TicketStatus.OPEN);
        assertThat(resumed.sla().paused()).isFalse();
        // Paused 6h on Monday and 2h on Tuesday: 24h + 8h of business time from Monday 10:00.
        assertThat(resumed.sla().resolutionDueAt()).isEqualTo(Instant.parse("2027-03-05T10:00:00Z"));
        assertThat(resumed.sla().resolutionMinutesUsed()).isEqualTo(60);
    }

    @Test
    void workflowRulesAreEnforced() {
        TicketResponse ticket = open("Spam?", TicketPriority.LOW);
        ticketService.unassign(ticket.reference(), lena);

        assertThatThrownBy(() -> ticketService.changeStatus(ticket.reference(),
                new StatusChangeRequest(TicketStatus.RESOLVED, alice, null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Assign the ticket before resolving it");
        assertThatThrownBy(() -> ticketService.changeStatus(ticket.reference(),
                new StatusChangeRequest(TicketStatus.CLOSED, alice, null)))
                .hasMessage("Only leads and admins can close a ticket that has not been resolved");
        assertThatThrownBy(() -> ticketService.addComment(ticket.reference(),
                new CommentRequest(AuthorType.CUSTOMER, null, dana, "Secret", true)))
                .hasMessage("Customers cannot add internal notes");

        ticketService.changeStatus(ticket.reference(), new StatusChangeRequest(TicketStatus.CLOSED, lena, "Spam"));

        assertThat(ticketService.get(ticket.reference()).closedAt()).isEqualTo(TestClockConfig.MONDAY_10AM);
        assertThatThrownBy(() -> ticketService.addComment(ticket.reference(),
                new CommentRequest(AuthorType.CUSTOMER, null, dana, "Hello?", false)))
                .hasMessage("This ticket is closed; please open a new ticket");
    }

    @Test
    void onlyLeadsCanTakeATicketAwayFromAnotherAgent() {
        TicketResponse ticket = open("Cannot log in", TicketPriority.NORMAL);
        assertThat(ticket.assigneeId()).isEqualTo(alice);

        assertThatThrownBy(() -> ticketService.assign(ticket.reference(), new AssignmentRequest(bob, null, bob)))
                .hasMessage("Only leads and admins can take a ticket away from another agent");

        TicketResponse reassigned = ticketService.assign(ticket.reference(), new AssignmentRequest(bob, null, lena));

        assertThat(reassigned.assigneeName()).isEqualTo("Bob");
    }

    @Test
    void sweepFlagsBreachesOnceAndClosesStaleResolvedTickets() {
        TicketResponse urgent = open("Checkout is down", TicketPriority.URGENT);
        TicketResponse normal = open("Change billing e-mail", TicketPriority.NORMAL);
        clock.set("2027-03-01T10:20:00Z");
        ticketService.addComment(normal.reference(),
                new CommentRequest(AuthorType.AGENT, bob, null, "Done, it is updated", false));
        clock.set("2027-03-01T10:30:00Z");
        ticketService.changeStatus(normal.reference(), new StatusChangeRequest(TicketStatus.RESOLVED, bob, null));

        clock.set("2027-03-01T15:00:00Z");
        assertThat(slaMonitor.sweep()).isEqualTo(new SweepResult(1, 1, 0));
        assertThat(slaMonitor.sweep()).isEqualTo(new SweepResult(0, 0, 0));

        TicketResponse breached = ticketService.get(urgent.reference());
        assertThat(breached.sla().firstResponseBreached()).isTrue();
        assertThat(breached.sla().resolutionBreached()).isTrue();
        assertThat(ticketService.history(urgent.reference()).stream().map(EventResponse::type))
                .contains(TicketEventType.FIRST_RESPONSE_BREACHED, TicketEventType.RESOLUTION_BREACHED);
        assertThat(ticketService.search(new TicketSearchCriteria(null, null, null, null, null, null, null, null, true),
                TicketSort.NEWEST, 0, 20).content())
                .extracting(TicketResponse::reference)
                .containsExactly(urgent.reference());

        clock.set("2027-03-04T11:00:00Z");
        assertThat(slaMonitor.sweep()).isEqualTo(new SweepResult(0, 0, 1));

        assertThat(ticketService.get(normal.reference()).status()).isEqualTo(TicketStatus.CLOSED);
        assertThat(ticketService.comments(normal.reference(), true))
                .last()
                .satisfies(comment -> {
                    assertThat(comment.authorType()).isEqualTo(AuthorType.SYSTEM);
                    assertThat(comment.body()).startsWith("Closed automatically after 3 days");
                });
    }

    @Test
    void movingToAnotherTeamReplansAndReleasesTheAssignee() {
        Long billing = teamService.create(new CreateTeamRequest("Billing", null)).id();
        agentService.create(new CreateAgentRequest("carl@desk.test", "Carl", AgentRole.AGENT, billing, null));
        TicketResponse ticket = open("Charged twice", TicketPriority.NORMAL);
        clock.advance(Duration.ofMinutes(15));

        TicketResponse moved = ticketService.update(ticket.reference(),
                new UpdateTicketRequest(lena, null, TicketPriority.URGENT, billing, List.of("Refund")));

        assertThat(moved.teamName()).isEqualTo("Billing");
        assertThat(moved.assigneeId()).isNull();
        assertThat(moved.priority()).isEqualTo(TicketPriority.URGENT);
        assertThat(moved.sla().firstResponseDueAt()).isEqualTo(Instant.parse("2027-03-01T11:00:00Z"));
        assertThat(moved.tags()).containsExactly("refund");
        assertThat(ticketService.history(ticket.reference()).stream().map(EventResponse::type))
                .contains(TicketEventType.PRIORITY_CHANGED, TicketEventType.TEAM_CHANGED,
                        TicketEventType.UNASSIGNED, TicketEventType.TAGS_CHANGED);

        assertThatThrownBy(() -> ticketService.assign(ticket.reference(), new AssignmentRequest(bob, null, lena)))
                .hasMessage("Bob is not a member of team Billing");
        assertThat(ticketService.assign(ticket.reference(), new AssignmentRequest(null, true, lena)).assigneeName())
                .isEqualTo("Carl");
    }

    @Test
    void summaryReportCoversVolumeComplianceAndWorkload() {
        TicketResponse quick = open("Password reset", TicketPriority.NORMAL);
        TicketResponse slow = open("Data export", TicketPriority.NORMAL);
        assertThat(slow.assigneeName()).isEqualTo("Bob");

        clock.set("2027-03-01T10:30:00Z");
        ticketService.addComment(quick.reference(), new CommentRequest(AuthorType.AGENT, alice, null, "Sent", false));
        clock.set("2027-03-01T11:00:00Z");
        ticketService.changeStatus(quick.reference(), new StatusChangeRequest(TicketStatus.RESOLVED, alice, null));
        clock.set("2027-03-01T15:00:00Z");
        ticketService.addComment(slow.reference(), new CommentRequest(AuthorType.AGENT, bob, null, "On it", false));

        SummaryReport report = reportService.summary(LocalDate.parse("2027-03-01"), LocalDate.parse("2027-03-01"));

        assertThat(report.created()).isEqualTo(2);
        assertThat(report.resolved()).isEqualTo(1);
        assertThat(report.firstResponse().measured()).isEqualTo(2);
        assertThat(report.firstResponse().breached()).isEqualTo(1);
        assertThat(report.firstResponse().percentMet()).isEqualTo(50.0);
        assertThat(report.resolution().percentMet()).isEqualTo(100.0);
        // 30 and 300 business minutes
        assertThat(report.averageFirstResponseMinutes()).isEqualTo(165.0);
        assertThat(report.backlogByStatus()).containsEntry(TicketStatus.OPEN, 1L).containsEntry(TicketStatus.NEW, 0L);
        assertThat(report.backlogByPriority()).containsEntry(TicketPriority.NORMAL, 1L);
        assertThat(report.agents()).extracting(AgentWorkload::name).containsExactly("Alice", "Bob", "Lena");
        assertThat(report.agents().get(0).resolvedInPeriod()).isEqualTo(1);
        assertThat(report.agents().get(1).activeTickets()).isEqualTo(1);

        assertThatThrownBy(() -> reportService.summary(LocalDate.parse("2027-03-02"), LocalDate.parse("2027-03-01")))
                .isInstanceOf(BusinessRuleException.class);
    }

    private TicketResponse open(String subject, TicketPriority priority) {
        return ticketService.create(new CreateTicketRequest(subject, "Details: " + subject, priority,
                TicketChannel.EMAIL, dana, null, supportTeam, List.of("Billing", "billing", " VIP ")));
    }
}
