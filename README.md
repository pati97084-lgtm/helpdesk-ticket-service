# helpdesk-ticket-service

[![CI](https://github.com/pati97084-lgtm/helpdesk-ticket-service/actions/workflows/ci.yml/badge.svg)](https://github.com/pati97084-lgtm/helpdesk-ticket-service/actions/workflows/ci.yml)

Backend for a customer support desk: tickets move through a status workflow, get
assigned to agents automatically or by hand, carry a public conversation plus
internal notes, and are measured against SLA targets that are counted in **business
hours**, not wall-clock time.

## Features

- **Status workflow.** `NEW → OPEN ⇄ PENDING / ON_HOLD → RESOLVED → CLOSED`, with
  reopening from `RESOLVED`. Invalid transitions are rejected with `422`.
- **Business-hours SLAs.** Each priority has a first-response and a resolution target
  (e.g. urgent: 1h / 4h). Due dates skip nights, weekends and configured holidays, and
  handle daylight-saving changes.
- **Paused clocks.** While a ticket waits on the customer (`PENDING`), a third party
  (`ON_HOLD`) or sits `RESOLVED`, the resolution clock stops. Paused business time is
  added back to the due date when work resumes.
- **Breach detection.** Late replies and resolutions are flagged as they happen; a
  scheduled sweep also flags tickets that are overdue while sitting in a queue and
  closes resolved tickets the customer never came back to (after 3 days by default).
- **Automatic assignment.** New tickets for a team go to the active member with the
  fewest active tickets who is under their capacity; ties go to whoever was assigned
  least recently.
- **Conversation rules.** The first public agent reply records the first response,
  opens the ticket and claims it if unassigned. A customer reply reopens tickets that
  were pending or resolved. Internal notes are never returned unless asked for.
- **Roles.** Only leads and admins can take a ticket away from another agent or close a
  ticket that was never resolved.
- **Audit trail.** Every change (status, priority, team, assignee, tags, breaches) is
  stored as an event with who made it and when.
- **Macros.** Canned replies with placeholders (`{{customer.firstName}}`,
  `{{ticket.reference}}`, `{{agent.name}}`, ...) that can also add tags and change the
  status. They run through the normal ticket operations in one transaction, so SLA
  tracking and the audit trail work as usual. Unknown placeholders are rejected when
  the macro is saved.
- **Customer satisfaction.** Customers can rate a resolved ticket once, 1-5, within 14
  days. The rating is credited to the agent who owned the ticket.
- **Reporting.** Volume, backlog by status and priority, SLA compliance, average
  business minutes to first response, CSAT and per-agent workload for any period.

## Tech stack

Java 21, Spring Boot 3.5 (Web, Data JPA, Validation, Actuator, Scheduling),
Hibernate, Flyway, PostgreSQL (H2 for local runs and tests), springdoc-openapi,
JUnit 5, AssertJ, MockMvc.

## Running locally

```bash
mvn spring-boot:run
```

The default profile uses in-memory H2. Swagger UI: http://localhost:8080/swagger-ui.html

With PostgreSQL:

```bash
docker compose up --build
```

## Example

```bash
# A team and an agent
curl -s -X POST localhost:8080/api/teams -H 'Content-Type: application/json' \
  -d '{"name": "Support"}'
curl -s -X POST localhost:8080/api/agents -H 'Content-Type: application/json' \
  -d '{"email": "sam@example.com", "displayName": "Sam", "role": "AGENT", "teamId": 1}'

# A ticket from a new customer; it is assigned to Sam automatically
curl -s -X POST localhost:8080/api/tickets -H 'Content-Type: application/json' -d '{
  "subject": "Invoice missing", "description": "No invoice for March",
  "priority": "HIGH", "channel": "EMAIL", "teamId": 1,
  "customer": {"email": "erin@example.com", "name": "Erin"}
}'

# Reply, then wait for the customer
curl -s -X POST localhost:8080/api/tickets/HD-1/comments -H 'Content-Type: application/json' \
  -d '{"authorType": "AGENT", "agentId": 1, "body": "Which account is this for?"}'
curl -s -X POST localhost:8080/api/tickets/HD-1/status -H 'Content-Type: application/json' \
  -d '{"status": "PENDING", "agentId": 1}'

# Or do both with a macro
curl -s -X POST localhost:8080/api/macros -H 'Content-Type: application/json' -d '{
  "name": "Ask for account", "setStatus": "PENDING", "addTags": ["awaiting-info"],
  "body": "Hi {{customer.firstName}}, which account is {{ticket.reference}} about? {{agent.name}}"
}'
curl -s -X POST localhost:8080/api/tickets/HD-1/macros/1 -H 'Content-Type: application/json' \
  -d '{"agentId": 1}'
```

## API overview

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/api/tickets` | Open a ticket (existing `customerId` or new `customer`) |
| `GET` | `/api/tickets` | Search: `status`, `priority`, `assigneeId`, `unassigned`, `teamId`, `customerId`, `tag`, `q`, `breached`, `sort` |
| `GET` | `/api/tickets/{ref}` | Ticket with SLA status (`HD-42` or `42`) |
| `PATCH` | `/api/tickets/{ref}` | Subject, priority, team, tags |
| `POST` | `/api/tickets/{ref}/status` | Change status, optionally with an internal note |
| `PUT` | `/api/tickets/{ref}/assignee` | Assign to an agent or `{"auto": true}` |
| `DELETE` | `/api/tickets/{ref}/assignee` | Back to the team queue |
| `POST` | `/api/tickets/{ref}/comments` | Agent reply, internal note or customer reply |
| `GET` | `/api/tickets/{ref}/comments` | Conversation (`includeInternal=true` for notes) |
| `GET` | `/api/tickets/{ref}/events` | Audit trail |
| `POST` | `/api/tickets/{ref}/macros/{macroId}` | Apply a macro as an agent |
| `POST`/`GET` | `/api/tickets/{ref}/satisfaction` | Customer rating (CSAT) |
| `POST`/`GET` | `/api/macros` | Create and list macros |
| `POST` | `/api/macros/{id}/deactivate` | Retire a macro |
| `POST`/`GET` | `/api/teams` | Teams |
| `POST`/`GET`/`PATCH` | `/api/agents` | Agents, roles, capacity |
| `POST`/`GET` | `/api/customers` | Customers |
| `GET` | `/api/reports/summary?from=&to=` | Period report |

Errors use RFC 9457 problem details (`application/problem+json`).

## Configuration

```yaml
helpdesk:
  ticket-prefix: HD
  auto-assign: true
  auto-close-resolved-after: P3D
  business-hours:
    zone: Europe/London
    opens-at: "09:00"
    closes-at: "17:00"
    working-days: [MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY]
    holidays: ["2027-12-27", "2027-12-28"]
  sla:
    urgent: { first-response: PT1H, resolution: PT4H }
    high:   { first-response: PT2H, resolution: PT8H }
    normal: { first-response: PT4H, resolution: PT24H }
    low:    { first-response: PT8H, resolution: PT40H }
  scheduling:
    enabled: true          # turn off on all but one instance
    sweep-interval: PT1M
```

## Design notes

- SLA arithmetic lives in `BusinessCalendar` and is unit-tested against weekends,
  holidays and the March daylight-saving change.
- The SLA state is kept on the ticket (`sla_paused_at`, `sla_paused_seconds`), so due
  dates can be recalculated at any time, e.g. when the priority changes.
- Integration tests replace the system clock with a controllable one, so scenarios
  like "customer replies the next morning" run instantly and deterministically.
- Ticket references (`HD-1042`) are derived from the primary key, so no extra sequence
  is needed and both forms work in URLs.

## Project layout

```
src/main/java/io/github/pati97084/helpdesk
├── ticket       tickets, workflow, comments, events, search, assignment
├── sla          business calendar, SLA policy, breach sweep
├── agent        agents and roles
├── team         teams
├── customer     customers
├── macro        canned replies
├── satisfaction customer satisfaction ratings
├── report       summary reporting
├── web          error handling
├── config       properties, beans, scheduling
└── common       shared exceptions and paging
```

## License

MIT
