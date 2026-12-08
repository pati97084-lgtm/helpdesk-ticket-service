package io.github.pati97084.helpdesk.sla;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.pati97084.helpdesk.ticket.TicketPriority;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SlaPolicyTest {

    @Test
    void usesConfiguredTargetsAndFallsBackToDefaults() {
        SlaTarget urgent = new SlaTarget(Duration.ofMinutes(30), Duration.ofHours(2));
        SlaPolicy policy = new SlaPolicy(Map.of("urgent", urgent));

        assertThat(policy.targetFor(TicketPriority.URGENT)).isEqualTo(urgent);
        assertThat(policy.targetFor(TicketPriority.LOW)).isEqualTo(SlaPolicy.DEFAULTS.get(TicketPriority.LOW));
    }

    @Test
    void defaultsCoverEveryPriority() {
        SlaPolicy policy = SlaPolicy.defaults();

        for (TicketPriority priority : TicketPriority.values()) {
            assertThat(policy.targetFor(priority)).isNotNull();
        }
        assertThat(policy.targetFor(TicketPriority.URGENT).resolution())
                .isLessThan(policy.targetFor(TicketPriority.LOW).resolution());
    }

    @Test
    void targetsMustBePositiveAndOrdered() {
        assertThatThrownBy(() -> new SlaTarget(Duration.ZERO, Duration.ofHours(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SlaTarget(Duration.ofHours(5), Duration.ofHours(1)))
                .hasMessageContaining("cannot be longer");
        assertThatThrownBy(() -> new SlaTarget(null, Duration.ofHours(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void priorityOrdering() {
        assertThat(TicketPriority.URGENT.isAbove(TicketPriority.HIGH)).isTrue();
        assertThat(TicketPriority.LOW.isAbove(TicketPriority.NORMAL)).isFalse();
    }
}
