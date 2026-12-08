package io.github.pati97084.helpdesk.sla;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "helpdesk.scheduling", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SlaSweepJob {

    private static final Logger log = LoggerFactory.getLogger(SlaSweepJob.class);

    private final SlaMonitor monitor;

    public SlaSweepJob(SlaMonitor monitor) {
        this.monitor = monitor;
    }

    @Scheduled(initialDelayString = "PT30S", fixedDelayString = "${helpdesk.scheduling.sweep-interval:PT1M}")
    public void run() {
        SweepResult result = monitor.sweep();
        if (result.hasChanges()) {
            log.info("SLA sweep: {} first-response breach(es), {} resolution breach(es), {} ticket(s) auto-closed",
                    result.firstResponseBreaches(), result.resolutionBreaches(), result.autoClosed());
        }
    }
}
