package io.github.pati97084.helpdesk;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.pati97084.helpdesk.support.MutableClock;
import io.github.pati97084.helpdesk.support.TestClockConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "helpdesk.scheduling.enabled=false")
@AutoConfigureMockMvc
@Import(TestClockConfig.class)
@Transactional
class TicketApiTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private MutableClock clock;

    private long teamId;
    private long agentId;

    @BeforeEach
    void setUp() throws Exception {
        clock.set(TestClockConfig.MONDAY_10AM);
        teamId = idOf(postJson("/api/teams", "{\"name\": \"Support\"}").andExpect(status().isCreated()));
        agentId = idOf(postJson("/api/agents", """
                {"email": "sam@desk.test", "displayName": "Sam", "role": "AGENT", "teamId": %d}
                """.formatted(teamId)).andExpect(status().isCreated()));
    }

    @Test
    void ticketLifecycleOverHttp() throws Exception {
        String body = postJson("/api/tickets", """
                {"subject": "Invoice missing", "description": "No invoice for March", "priority": "HIGH",
                 "channel": "WEB", "customer": {"email": "Erin@Example.com", "name": "Erin"},
                 "teamId": %d, "tags": ["Invoices"]}
                """.formatted(teamId))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("/api/tickets/HD-")))
                .andExpect(jsonPath("$.reference").value(startsWith("HD-")))
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.assigneeName").value("Sam"))
                .andExpect(jsonPath("$.customerEmail").value("erin@example.com"))
                .andExpect(jsonPath("$.tags[0]").value("invoices"))
                .andExpect(jsonPath("$.sla.firstResponseDueAt").value("2027-03-01T12:00:00Z"))
                .andReturn().getResponse().getContentAsString();
        String reference = JsonPath.read(body, "$.reference");
        Number id = JsonPath.read(body, "$.id");

        postJson("/api/tickets/" + reference + "/comments", """
                {"authorType": "AGENT", "agentId": %d, "body": "Looking into it"}
                """.formatted(agentId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.authorName").value("Sam"));
        mvc.perform(get("/api/tickets/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.sla.firstRespondedAt").value(notNullValue()));

        postJson("/api/tickets/" + reference + "/status", """
                {"status": "PENDING", "agentId": %d, "note": "Waiting for the account number"}
                """.formatted(agentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.sla.paused").value(true));

        postJson("/api/tickets/" + reference + "/comments",
                "{\"authorType\": \"CUSTOMER\", \"body\": \"It is 12345\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.authorName").value("Erin"));
        mvc.perform(get("/api/tickets/" + reference)).andExpect(jsonPath("$.status").value("OPEN"));

        postJson("/api/tickets/" + reference + "/status",
                "{\"status\": \"RESOLVED\", \"agentId\": %d}".formatted(agentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolvedAt").value(notNullValue()));

        mvc.perform(get("/api/tickets/" + reference + "/comments"))
                .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/tickets/" + reference + "/comments").param("includeInternal", "true"))
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[1].internal").value(true));
        mvc.perform(get("/api/tickets/" + reference + "/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("CREATED"))
                .andExpect(jsonPath("$[0].actorName").value("system"));
    }

    @Test
    void searchSupportsFiltersAndSorting() throws Exception {
        createTicket("Checkout outage", "URGENT", teamId, "[\"outage\"]");
        createTicket("Printer jam", "LOW", null, "[]");
        createTicket("Partial outage in EU", "NORMAL", teamId, "[\"Outage\"]");

        mvc.perform(get("/api/tickets").param("priority", "URGENT"))
                .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/tickets").param("tag", "OUTAGE"))
                .andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get("/api/tickets").param("unassigned", "true"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].subject").value("Printer jam"));
        mvc.perform(get("/api/tickets").param("status", "NEW", "OPEN").param("q", "printer"))
                .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/tickets").param("sort", "DUE_SOONEST"))
                .andExpect(jsonPath("$.content[0].subject").value("Checkout outage"));
        mvc.perform(get("/api/tickets").param("assigneeId", String.valueOf(agentId)))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void reportsErrorsAsProblemDetails() throws Exception {
        mvc.perform(get("/api/tickets/HD-999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Ticket HD-999999 not found"));
        mvc.perform(get("/api/tickets/INC-1")).andExpect(status().isNotFound());

        postJson("/api/tickets", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.subject").exists())
                .andExpect(jsonPath("$.errors.channel").exists());
        postJson("/api/tickets", "{\"subject\": \"Hi\", \"description\": \"Hello\", \"channel\": \"EMAIL\"}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("Either customerId or customer details are required"));

        String reference = createTicket("Question", "NORMAL", teamId, "[]");
        postJson("/api/tickets/" + reference + "/status",
                "{\"status\": \"NEW\", \"agentId\": %d}".formatted(agentId))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("A NEW ticket cannot be moved to NEW"));

        postJson("/api/teams", "{\"name\": \"support\"}").andExpect(status().isConflict());
        mvc.perform(get("/api/reports/summary").param("from", "2027-03-02").param("to", "2027-03-01"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void summaryReportIsAvailableOverHttp() throws Exception {
        createTicket("Question", "NORMAL", teamId, "[]");

        mvc.perform(get("/api/reports/summary").param("from", "2027-03-01").param("to", "2027-03-07"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(1))
                .andExpect(jsonPath("$.backlogByStatus.NEW").value(1))
                .andExpect(jsonPath("$.agents[0].name").value("Sam"))
                .andExpect(jsonPath("$.agents[0].activeTickets").value(1));
    }

    private String createTicket(String subject, String priority, Long team, String tagsJson) throws Exception {
        String json = """
                {"subject": "%s", "description": "Details", "priority": "%s", "channel": "EMAIL",
                 "customer": {"email": "frank@example.com", "name": "Frank"}, "teamId": %s, "tags": %s}
                """.formatted(subject, priority, team == null ? "null" : team.toString(), tagsJson);
        String body = postJson("/api/tickets", json)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.reference");
    }

    private ResultActions postJson(String url, String json) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static long idOf(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}
