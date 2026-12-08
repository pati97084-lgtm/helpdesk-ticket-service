package io.github.pati97084.helpdesk.ticket;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class TicketStatusTest {

    @ParameterizedTest(name = "{0} -> {1}: {2}")
    @CsvSource({
            "NEW, OPEN, true",
            "NEW, RESOLVED, true",
            "OPEN, PENDING, true",
            "PENDING, OPEN, true",
            "PENDING, ON_HOLD, false",
            "ON_HOLD, OPEN, true",
            "RESOLVED, OPEN, true",
            "RESOLVED, PENDING, false",
            "RESOLVED, CLOSED, true",
            "OPEN, NEW, false",
            "OPEN, OPEN, false"
    })
    void transitions(TicketStatus from, TicketStatus to, boolean allowed) {
        assertThat(from.canMoveTo(to)).isEqualTo(allowed);
    }

    @ParameterizedTest
    @EnumSource(value = TicketStatus.class, names = "CLOSED", mode = EnumSource.Mode.EXCLUDE)
    void everyOtherStatusCanBeClosed(TicketStatus status) {
        assertThat(status.canMoveTo(TicketStatus.CLOSED)).isTrue();
    }

    @Test
    void closedIsTerminal() {
        assertThat(TicketStatus.CLOSED.allowedTransitions()).isEmpty();
    }

    @Test
    void slaClockRunsOnlyWhileTheTeamOwnsTheNextStep() {
        assertThat(TicketStatus.NEW.isSlaPaused()).isFalse();
        assertThat(TicketStatus.OPEN.isSlaPaused()).isFalse();
        assertThat(TicketStatus.PENDING.isSlaPaused()).isTrue();
        assertThat(TicketStatus.ON_HOLD.isSlaPaused()).isTrue();
        assertThat(TicketStatus.RESOLVED.isSlaPaused()).isTrue();
    }

    @Test
    void activeStatusesCountTowardsWorkload() {
        assertThat(TicketStatus.PENDING.isActive()).isTrue();
        assertThat(TicketStatus.RESOLVED.isActive()).isFalse();
        assertThat(TicketStatus.CLOSED.isActive()).isFalse();
    }
}
