package io.github.pati97084.helpdesk.config;

import io.github.pati97084.helpdesk.sla.BusinessCalendar;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AppConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public BusinessCalendar businessCalendar(HelpdeskProperties properties) {
        HelpdeskProperties.BusinessHours hours = properties.businessHours();
        List<String> holidays = hours.holidays() == null ? List.of() : hours.holidays();
        Set<LocalDate> holidayDates = holidays.stream()
                .map(String::strip)
                .map(LocalDate::parse)
                .collect(Collectors.toUnmodifiableSet());
        return new BusinessCalendar(
                hours.zone(),
                LocalTime.parse(hours.opensAt()),
                LocalTime.parse(hours.closesAt()),
                hours.workingDays(),
                holidayDates);
    }

    @Bean
    public OpenAPI helpdeskOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Helpdesk Ticket API")
                .version("v1")
                .description("Support tickets with business-hours SLAs, agent assignment, "
                        + "conversation history and reporting.")
                .license(new License().name("MIT")));
    }
}
