package io.github.pati97084.helpdesk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.pati97084.helpdesk.agent.AgentRole;
import io.github.pati97084.helpdesk.agent.AgentService;
import io.github.pati97084.helpdesk.agent.CreateAgentRequest;
import io.github.pati97084.helpdesk.common.BusinessRuleException;
import io.github.pati97084.helpdesk.common.ConflictException;
import io.github.pati97084.helpdesk.customer.CreateCustomerRequest;
import io.github.pati97084.helpdesk.customer.CustomerService;
import io.github.pati97084.helpdesk.macro.ApplyMacroRequest;
import io.github.pati97084.helpdesk.macro.CreateMacroRequest;
import io.github.pati97084.helpdesk.macro.MacroResponse;
import io.github.pati97084.helpdesk.macro.MacroService;
import io.github.pati97084.helpdesk.report.ReportService;
import io.github.pati97084.helpdesk.report.SatisfactionSummary;
import io.github.pati97084.helpdesk.satisfaction.SatisfactionRequest;
import io.github.pati97084.helpdesk.satisfaction.SatisfactionResponse;
import io.github.pati97084.helpdesk.satisfaction.SatisfactionService;
import io.github.pati97084.helpdesk.support.MutableClock;
import io.github.pati97084.helpdesk.support.TestClockConfig;
import io.github.pati97084.helpdesk.team.CreateTeamRequest;
import io.github.pati97084.helpdesk.team.TeamService;
import io.github.pati97084.helpdesk.ticket.AuthorType;
import io.github.pati97084.helpdesk.ticket.TicketChannel;
import io.github.pati97084.helpdesk.ticket.TicketEventType;
import io.github.pati97084.helpdesk.ticket.TicketPriority;
import io.github.pati97084.helpdesk.ticket.TicketService;
import io.github.pati97084.helpdesk.ticket.TicketStatus;
import io.github.pati97084.helpdesk.ticket.dto.CommentRequest;
import io.github.pati97084.helpdesk.ticket.dto.CreateTicketRequest;
import io.github.pati97084.helpdesk.ticket.dto.EventResponse;
import io.github.pati97084.helpdesk.ticket.dto.StatusChangeRequest;
import io.github.pati97084.helpdesk.ticket.dto.TicketResponse;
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

@SpringBootTest(properties = "helpdesk.scheduling.enabled=false")
@Import(TestClockConfig.class)
@Transactional
class CsatAndMacroIntegrationTest {

    @Autowired
    private TicketService ticketService;
    @Autowired
    private TeamService teamService;
    @Autowired
    private AgentService agentService;
    @Autowired
    private CustomerService customerService;
    @Autowired
    private MacroService macroService;
    @Autowired
    private SatisfactionService satisfactionService;
    @Autowired
    private ReportService reportService;
    @Autowired
    private MutableClock clock;

    private Long team;
    private Long alice;
    private Long dana;

    @BeforeEach
    void setUp() {
        clock.set(TestClockConfig.MONDAY_10AM);
        team = teamService.create(new CreateTeamRequest("Support", null)).id();
        alice = agentService.create(new CreateAgentRequest("alice@desk.test", "Alice", AgentRole.AGENT, team, 10)).id();
        dana = customerService.create(new CreateCustomerRequest("dana@example.com", "Dana Scully", null)).id();
    }

    @Test
    void macroRepliesAddsTagsAndMovesTheTicket() {
        MacroResponse macro = macroService.create(new CreateMacroRequest("Need order number",
                "Hi {{customer.firstName}}, could you send the order number for {{ticket.reference}}? {{agent.name}}",
                TicketStatus.PENDING, List.of("Awaiting-Info")));
        TicketResponse ticket = open("Refund missing");
        clock.advance(Duration.ofMinutes(20));

        TicketResponse updated = macroService.apply(ticket.reference(), macro.id(), new ApplyMacroRequest(alice));

        assertThat(updated.status()).isEqualTo(TicketStatus.PENDING);
        assertThat(updated.tags()).containsExactly("awaiting-info", "billing");
        assertThat(updated.sla().firstRespondedAt()).isEqualTo(Instant.parse("2027-03-01T10:20:00Z"));
        assertThat(ticketService.comments(ticket.reference(), false))
                .singleElement()
                .satisfies(comment -> assertThat(comment.body()).isEqualTo(
                        "Hi Dana, could you send the order number for " + ticket.reference() + "? Alice"));
        assertThat(ticketService.history(ticket.reference()).stream().map(EventResponse::type))
                .contains(TicketEventType.TAGS_CHANGED, TicketEventType.MACRO_APPLIED);
    }

    @Test
    void macroRulesAreEnforced() {
        MacroResponse thanks = macroService.create(new CreateMacroRequest("Thanks", "Thanks {{customer.name}}!",
                null, null));

        assertThatThrownBy(() -> macroService.create(new CreateMacroRequest("Order", "Order {{order.id}}", null, null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageStartingWith("Unknown placeholder(s): order.id");
        assertThatThrownBy(() -> macroService.create(new CreateMacroRequest("THANKS", "Again", null, null)))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> macroService.create(new CreateMacroRequest("Close it", "Bye", TicketStatus.CLOSED,
                null)))
                .hasMessage("Macros can only move tickets to OPEN, PENDING, ON_HOLD or RESOLVED");

        macroService.deactivate(thanks.id());

        assertThat(macroService.listActive()).extracting(MacroResponse::name).doesNotContain("Thanks");
        TicketResponse ticket = open("Question");
        assertThatThrownBy(() -> macroService.apply(ticket.reference(), thanks.id(), new ApplyMacroRequest(alice)))
                .hasMessage("Macro 'Thanks' is no longer active");
    }

    @Test
    void customersRateResolvedTicketsOnce() {
        TicketResponse ticket = open("Invoice address");
        assertThatThrownBy(() -> rate(ticket, dana, 5))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Only resolved tickets can be rated");

        resolve(ticket);
        Long otherCustomer = customerService.create(new CreateCustomerRequest("fox@example.com", "Fox", null)).id();
        assertThatThrownBy(() -> rate(ticket, otherCustomer, 5))
                .hasMessage("Only the customer who raised the ticket can rate it");

        SatisfactionResponse rating = rate(ticket, dana, 5);

        assertThat(rating.agentName()).isEqualTo("Alice");
        assertThat(rating.comment()).isEqualTo("Quick and friendly");
        assertThatThrownBy(() -> rate(ticket, dana, 1)).isInstanceOf(ConflictException.class);
        assertThat(satisfactionService.get(ticket.reference()).score()).isEqualTo(5);
        assertThat(ticketService.history(ticket.reference()).stream().map(EventResponse::type))
                .contains(TicketEventType.SATISFACTION_RATED);

        SatisfactionSummary summary = reportService.summary(LocalDate.parse("2027-03-01"), LocalDate.parse("2027-03-01"))
                .satisfaction();
        assertThat(summary.responses()).isEqualTo(1);
        assertThat(summary.averageScore()).isEqualTo(5.0);
        assertThat(summary.percentSatisfied()).isEqualTo(100.0);
    }

    @Test
    void ratingsCloseTwoWeeksAfterResolution() {
        TicketResponse ticket = open("Slow export");
        resolve(ticket);

        clock.set("2027-03-16T12:00:00Z");

        assertThatThrownBy(() -> rate(ticket, dana, 4))
                .hasMessage("Ratings must be given within 14 days of resolution");
    }

    private TicketResponse open(String subject) {
        return ticketService.create(new CreateTicketRequest(subject, "Details: " + subject, TicketPriority.NORMAL,
                TicketChannel.EMAIL, dana, null, team, List.of("billing")));
    }

    private void resolve(TicketResponse ticket) {
        ticketService.addComment(ticket.reference(),
                new CommentRequest(AuthorType.AGENT, alice, null, "Fixed, please check", false));
        clock.advance(Duration.ofMinutes(30));
        ticketService.changeStatus(ticket.reference(), new StatusChangeRequest(TicketStatus.RESOLVED, alice, null));
    }

    private SatisfactionResponse rate(TicketResponse ticket, Long customerId, int score) {
        return satisfactionService.rate(ticket.reference(),
                new SatisfactionRequest(customerId, score, "Quick and friendly"));
    }
}
