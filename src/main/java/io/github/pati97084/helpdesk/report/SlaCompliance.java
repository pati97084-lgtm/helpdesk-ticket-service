package io.github.pati97084.helpdesk.report;

/**
 * @param measured tickets the target applied to in the period
 * @param percentMet share that met the target, one decimal place; null when nothing was measured
 */
public record SlaCompliance(long measured, long met, long breached, Double percentMet) {

    public static SlaCompliance of(long measured, long breached) {
        long met = measured - breached;
        Double percent = measured == 0 ? null : Math.round(met * 1000.0 / measured) / 10.0;
        return new SlaCompliance(measured, met, breached, percent);
    }
}
