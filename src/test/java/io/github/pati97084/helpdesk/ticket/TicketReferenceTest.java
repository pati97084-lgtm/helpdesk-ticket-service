package io.github.pati97084.helpdesk.ticket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.pati97084.helpdesk.common.NotFoundException;
import org.junit.jupiter.api.Test;

class TicketReferenceTest {

    @Test
    void formatsWithPrefix() {
        assertThat(TicketReference.format("HD", 1042)).isEqualTo("HD-1042");
    }

    @Test
    void parsesReferencesAndBareNumbers() {
        assertThat(TicketReference.parse("HD", "HD-1042")).isEqualTo(1042);
        assertThat(TicketReference.parse("HD", "hd-7")).isEqualTo(7);
        assertThat(TicketReference.parse("HD", " 15 ")).isEqualTo(15);
    }

    @Test
    void rejectsOtherPrefixesAndGarbage() {
        assertThatThrownBy(() -> TicketReference.parse("HD", "INC-1042")).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> TicketReference.parse("HD", "HD-")).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> TicketReference.parse("HD", "twelve")).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> TicketReference.parse("HD", null)).isInstanceOf(NotFoundException.class);
    }
}
