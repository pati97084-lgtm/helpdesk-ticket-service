package io.github.pati97084.helpdesk.report;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SlaComplianceTest {

    @Test
    void computesShareMetToOneDecimal() {
        SlaCompliance compliance = SlaCompliance.of(3, 1);

        assertThat(compliance.met()).isEqualTo(2);
        assertThat(compliance.percentMet()).isEqualTo(66.7);
    }

    @Test
    void nothingMeasuredHasNoPercentage() {
        assertThat(SlaCompliance.of(0, 0).percentMet()).isNull();
    }

    @Test
    void allMet() {
        assertThat(SlaCompliance.of(8, 0).percentMet()).isEqualTo(100.0);
    }
}
