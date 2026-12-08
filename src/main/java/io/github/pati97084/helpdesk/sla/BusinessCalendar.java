package io.github.pati97084.helpdesk.sla;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.EnumSet;
import java.util.Set;

/**
 * Working hours of the support desk: one opening window per working day, in a single
 * time zone, minus public holidays. All SLA arithmetic goes through this class so that
 * "4 hours" means four hours of the desk being open, not four hours of wall-clock time.
 * Calculations are done on {@link ZonedDateTime}, so daylight saving changes are handled.
 */
public final class BusinessCalendar {

    /** Safety net for calendars with almost no working days. */
    private static final int MAX_DAYS_TO_SEARCH = 3 * 366;

    private final ZoneId zone;
    private final LocalTime opensAt;
    private final LocalTime closesAt;
    private final Set<DayOfWeek> workingDays;
    private final Set<LocalDate> holidays;

    public BusinessCalendar(ZoneId zone, LocalTime opensAt, LocalTime closesAt, Set<DayOfWeek> workingDays,
                            Set<LocalDate> holidays) {
        if (!opensAt.isBefore(closesAt)) {
            throw new IllegalArgumentException("opensAt must be before closesAt");
        }
        if (workingDays == null || workingDays.isEmpty()) {
            throw new IllegalArgumentException("At least one working day is required");
        }
        this.zone = zone;
        this.opensAt = opensAt;
        this.closesAt = closesAt;
        this.workingDays = EnumSet.copyOf(workingDays);
        this.holidays = Set.copyOf(holidays);
    }

    /** Monday to Friday, 09:00 to 17:00, no holidays. */
    public static BusinessCalendar standard(ZoneId zone) {
        return new BusinessCalendar(zone, LocalTime.of(9, 0), LocalTime.of(17, 0),
                EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), Set.of());
    }

    public ZoneId zone() {
        return zone;
    }

    public boolean isWorkingDay(LocalDate date) {
        return workingDays.contains(date.getDayOfWeek()) && !holidays.contains(date);
    }

    public boolean isOpen(Instant instant) {
        ZonedDateTime local = instant.atZone(zone);
        LocalTime time = local.toLocalTime();
        return isWorkingDay(local.toLocalDate()) && !time.isBefore(opensAt) && time.isBefore(closesAt);
    }

    /**
     * The instant at which {@code amount} of business time has passed since {@code start}.
     * A start outside business hours begins counting at the next opening.
     */
    public Instant plusBusinessTime(Instant start, Duration amount) {
        if (amount.isNegative()) {
            throw new IllegalArgumentException("amount must not be negative");
        }
        ZonedDateTime cursor = nextBusinessMoment(start.atZone(zone));
        long remaining = amount.getSeconds();

        while (true) {
            ZonedDateTime closing = closingOf(cursor.toLocalDate());
            long available = Duration.between(cursor, closing).getSeconds();
            if (remaining <= available) {
                return cursor.plusSeconds(remaining).toInstant();
            }
            remaining -= available;
            cursor = nextOpening(cursor.toLocalDate().plusDays(1));
        }
    }

    /** Business time between two instants; zero if {@code to} is not after {@code from}. */
    public Duration businessTimeBetween(Instant from, Instant to) {
        if (!to.isAfter(from)) {
            return Duration.ZERO;
        }
        ZonedDateTime start = from.atZone(zone);
        ZonedDateTime end = to.atZone(zone);
        long seconds = 0;
        for (LocalDate date = start.toLocalDate(); !date.isAfter(end.toLocalDate()); date = date.plusDays(1)) {
            if (!isWorkingDay(date)) {
                continue;
            }
            ZonedDateTime windowStart = later(openingOf(date), start);
            ZonedDateTime windowEnd = earlier(closingOf(date), end);
            if (windowEnd.isAfter(windowStart)) {
                seconds += Duration.between(windowStart, windowEnd).getSeconds();
            }
        }
        return Duration.ofSeconds(seconds);
    }

    /** {@code moment} itself if the desk is open then, otherwise the next opening. */
    private ZonedDateTime nextBusinessMoment(ZonedDateTime moment) {
        LocalDate date = moment.toLocalDate();
        if (isWorkingDay(date)) {
            ZonedDateTime opening = openingOf(date);
            if (moment.isBefore(opening)) {
                return opening;
            }
            if (moment.isBefore(closingOf(date))) {
                return moment;
            }
        }
        return nextOpening(date.plusDays(1));
    }

    private ZonedDateTime nextOpening(LocalDate from) {
        LocalDate date = from;
        for (int i = 0; i < MAX_DAYS_TO_SEARCH; i++) {
            if (isWorkingDay(date)) {
                return openingOf(date);
            }
            date = date.plusDays(1);
        }
        throw new IllegalStateException("No working day found within " + MAX_DAYS_TO_SEARCH + " days of " + from);
    }

    private ZonedDateTime openingOf(LocalDate date) {
        return date.atTime(opensAt).atZone(zone);
    }

    private ZonedDateTime closingOf(LocalDate date) {
        return date.atTime(closesAt).atZone(zone);
    }

    private static ZonedDateTime later(ZonedDateTime a, ZonedDateTime b) {
        return a.isAfter(b) ? a : b;
    }

    private static ZonedDateTime earlier(ZonedDateTime a, ZonedDateTime b) {
        return a.isBefore(b) ? a : b;
    }
}
