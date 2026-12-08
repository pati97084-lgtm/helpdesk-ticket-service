package io.github.pati97084.helpdesk.sla;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Uses Europe/London 09:00-17:00, Monday to Friday. In March 2027 London is on GMT
 * until Sunday 28 March, so wall-clock times equal UTC before that date.
 */
class BusinessCalendarTest {

    private static final ZoneId LONDON = ZoneId.of("Europe/London");

    private final BusinessCalendar calendar = new BusinessCalendar(
            LONDON,
            LocalTime.of(9, 0),
            LocalTime.of(17, 0),
            EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
            Set.of(LocalDate.parse("2027-12-27"), LocalDate.parse("2027-12-28")));

    @ParameterizedTest(name = "{0} + {1} = {2}")
    @CsvSource({
            // same day
            "2027-03-01T10:00:00Z, PT2H,  2027-03-01T12:00:00Z",
            // finishes exactly at closing time
            "2027-03-01T15:00:00Z, PT2H,  2027-03-01T17:00:00Z",
            // rolls into the next morning
            "2027-03-01T16:00:00Z, PT2H,  2027-03-02T10:00:00Z",
            // Friday afternoon rolls over the weekend
            "2027-03-05T16:30:00Z, PT1H,  2027-03-08T09:30:00Z",
            // several full days: 8h Mon + 8h Tue + 4h Wed
            "2027-03-01T09:00:00Z, PT20H, 2027-03-03T13:00:00Z",
            // zero duration inside business hours
            "2027-03-02T11:15:00Z, PT0S,  2027-03-02T11:15:00Z"
    })
    void addsBusinessTime(Instant start, Duration amount, Instant expected) {
        assertThat(calendar.plusBusinessTime(start, amount)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "start {0} begins counting at next opening")
    @CsvSource({
            // Saturday
            "2027-03-06T12:00:00Z, PT30M, 2027-03-08T09:30:00Z",
            // early Monday morning
            "2027-03-01T07:00:00Z, PT1H,  2027-03-01T10:00:00Z",
            // Monday evening
            "2027-03-01T18:00:00Z, PT1H,  2027-03-02T10:00:00Z"
    })
    void startOutsideBusinessHoursBeginsAtNextOpening(Instant start, Duration amount, Instant expected) {
        assertThat(calendar.plusBusinessTime(start, amount)).isEqualTo(expected);
    }

    @Test
    void skipsHolidays() {
        // Friday 24 Dec: one hour left; Mon 27 and Tue 28 are holidays.
        Instant due = calendar.plusBusinessTime(Instant.parse("2027-12-24T16:00:00Z"), Duration.ofHours(2));

        assertThat(due).isEqualTo(Instant.parse("2027-12-29T10:00:00Z"));
    }

    @Test
    void handlesTheSwitchToSummerTime() {
        // Clocks go forward on Sunday 28 March 2027; Monday opens at 09:00 BST = 08:00 UTC.
        Instant due = calendar.plusBusinessTime(Instant.parse("2027-03-26T16:00:00Z"), Duration.ofHours(2));

        assertThat(due).isEqualTo(Instant.parse("2027-03-29T09:00:00Z"));
    }

    @Test
    void measuresBusinessTimeBetweenInstants() {
        assertThat(calendar.businessTimeBetween(
                Instant.parse("2027-03-01T16:00:00Z"), Instant.parse("2027-03-02T10:30:00Z")))
                .isEqualTo(Duration.ofMinutes(150));
        assertThat(calendar.businessTimeBetween(
                Instant.parse("2027-03-05T16:00:00Z"), Instant.parse("2027-03-08T10:00:00Z")))
                .isEqualTo(Duration.ofHours(2));
    }

    @Test
    void businessTimeOutsideHoursIsZero() {
        assertThat(calendar.businessTimeBetween(
                Instant.parse("2027-03-06T09:00:00Z"), Instant.parse("2027-03-07T18:00:00Z")))
                .isZero();
        assertThat(calendar.businessTimeBetween(
                Instant.parse("2027-03-02T10:00:00Z"), Instant.parse("2027-03-01T10:00:00Z")))
                .isZero();
    }

    @Test
    void addingAndMeasuringAreConsistent() {
        Instant start = Instant.parse("2027-03-03T14:20:00Z");
        for (long minutes : new long[] {1, 45, 160, 480, 1_000, 5_000}) {
            Instant end = calendar.plusBusinessTime(start, Duration.ofMinutes(minutes));

            assertThat(calendar.businessTimeBetween(start, end)).isEqualTo(Duration.ofMinutes(minutes));
        }
    }

    @Test
    void reportsWhetherTheDeskIsOpen() {
        assertThat(calendar.isOpen(Instant.parse("2027-03-01T09:00:00Z"))).isTrue();
        assertThat(calendar.isOpen(Instant.parse("2027-03-01T16:59:59Z"))).isTrue();
        assertThat(calendar.isOpen(Instant.parse("2027-03-01T17:00:00Z"))).isFalse();
        assertThat(calendar.isOpen(Instant.parse("2027-03-06T12:00:00Z"))).isFalse();
        assertThat(calendar.isOpen(Instant.parse("2027-12-27T12:00:00Z"))).isFalse();
    }

    @Test
    void rejectsInvalidConfiguration() {
        assertThatThrownBy(() -> new BusinessCalendar(LONDON, LocalTime.of(17, 0), LocalTime.of(9, 0),
                EnumSet.of(DayOfWeek.MONDAY), Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BusinessCalendar(LONDON, LocalTime.of(9, 0), LocalTime.of(17, 0),
                Set.of(), Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> calendar.plusBusinessTime(Instant.now(), Duration.ofMinutes(-1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
