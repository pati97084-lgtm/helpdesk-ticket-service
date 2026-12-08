package io.github.pati97084.helpdesk.report;

import java.util.Map;

/**
 * CSAT for a period.
 *
 * @param averageScore mean score to one decimal place; null without responses
 * @param percentSatisfied share of 4 and 5 scores, the usual CSAT figure; null without responses
 */
public record SatisfactionSummary(long responses, Double averageScore, Double percentSatisfied) {

    public static SatisfactionSummary of(Map<Integer, Long> countsByScore) {
        long responses = 0;
        long total = 0;
        long satisfied = 0;
        for (Map.Entry<Integer, Long> entry : countsByScore.entrySet()) {
            responses += entry.getValue();
            total += entry.getKey() * entry.getValue();
            if (entry.getKey() >= 4) {
                satisfied += entry.getValue();
            }
        }
        if (responses == 0) {
            return new SatisfactionSummary(0, null, null);
        }
        return new SatisfactionSummary(responses,
                Math.round(total * 10.0 / responses) / 10.0,
                Math.round(satisfied * 1000.0 / responses) / 10.0);
    }
}
