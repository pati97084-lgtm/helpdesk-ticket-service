package io.github.pati97084.helpdesk.ticket;

import io.github.pati97084.helpdesk.common.NotFoundException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Human-readable ticket references such as {@code HD-1042}. The number is the
 * ticket's database id, so references never need a separate sequence. Paths accept
 * either the full reference or the bare number.
 */
public final class TicketReference {

    private static final Pattern PATTERN = Pattern.compile("(?:([A-Za-z]+)-)?([0-9]{1,18})");

    private TicketReference() {
    }

    public static String format(String prefix, long id) {
        return prefix + "-" + id;
    }

    /**
     * @throws NotFoundException if the value is not a reference with this prefix or a number
     */
    public static long parse(String prefix, String value) {
        if (value == null) {
            throw new NotFoundException("Ticket", null);
        }
        Matcher matcher = PATTERN.matcher(value.strip());
        if (!matcher.matches()) {
            throw new NotFoundException("Ticket", value);
        }
        String givenPrefix = matcher.group(1);
        if (givenPrefix != null && !givenPrefix.equalsIgnoreCase(prefix)) {
            throw new NotFoundException("Ticket", value);
        }
        return Long.parseLong(matcher.group(2));
    }
}
