package io.github.pati97084.helpdesk.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class SatisfactionSummaryTest {

    @Test
    void countsFoursAndFivesAsSatisfied() {
        SatisfactionSummary summary = SatisfactionSummary.of(Map.of(5, 4L, 4, 2L, 2, 1L, 1, 1L));

        assertThat(summary.responses()).isEqualTo(8);
        // (20 + 8 + 2 + 1) / 8 = 3.875
        assertThat(summary.averageScore()).isEqualTo(3.9);
        assertThat(summary.percentSatisfied()).isEqualTo(75.0);
    }

    @Test
    void noResponsesMeansNoFigures() {
        SatisfactionSummary summary = SatisfactionSummary.of(Map.of());

        assertThat(summary.responses()).isZero();
        assertThat(summary.averageScore()).isNull();
        assertThat(summary.percentSatisfied()).isNull();
    }
}
