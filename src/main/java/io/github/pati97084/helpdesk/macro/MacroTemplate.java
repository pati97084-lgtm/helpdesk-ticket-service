package io.github.pati97084.helpdesk.macro;

import io.github.pati97084.helpdesk.common.BusinessRuleException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tiny template language for canned replies: {@code {{name}}} is replaced with a value.
 * Only a fixed set of placeholders exists, and templates are checked when a macro is
 * saved so agents never send a reply with a raw placeholder in it.
 */
public final class MacroTemplate {

    public static final Set<String> PLACEHOLDERS = Set.of(
            "customer.name", "customer.firstName", "ticket.reference", "ticket.subject", "agent.name");

    private static final String OPEN = "{{";
    private static final String CLOSE = "}}";

    private MacroTemplate() {
    }

    /** Placeholder names in order of appearance. */
    public static List<String> placeholders(String template) {
        List<String> names = new ArrayList<>();
        int from = 0;
        while (true) {
            int open = template.indexOf(OPEN, from);
            if (open < 0) {
                return names;
            }
            int close = closingBrace(template, open);
            names.add(template.substring(open + OPEN.length(), close).strip());
            from = close + CLOSE.length();
        }
    }

    /** @throws BusinessRuleException if the template uses a placeholder that does not exist */
    public static void validate(String template) {
        List<String> unknown = placeholders(template).stream()
                .filter(name -> !PLACEHOLDERS.contains(name))
                .distinct()
                .toList();
        if (!unknown.isEmpty()) {
            throw new BusinessRuleException("Unknown placeholder(s): " + String.join(", ", unknown)
                    + ". Available: " + String.join(", ", PLACEHOLDERS.stream().sorted().toList()));
        }
    }

    public static String render(String template, Map<String, String> values) {
        StringBuilder out = new StringBuilder(template.length() + 64);
        int from = 0;
        while (true) {
            int open = template.indexOf(OPEN, from);
            if (open < 0) {
                out.append(template, from, template.length());
                return out.toString();
            }
            int close = closingBrace(template, open);
            out.append(template, from, open);
            String name = template.substring(open + OPEN.length(), close).strip();
            String value = values.get(name);
            if (value == null) {
                throw new BusinessRuleException("No value for placeholder " + name);
            }
            out.append(value);
            from = close + CLOSE.length();
        }
    }

    private static int closingBrace(String template, int open) {
        int close = template.indexOf(CLOSE, open + OPEN.length());
        if (close < 0) {
            throw new BusinessRuleException("Placeholder starting at position " + open + " is not closed");
        }
        return close;
    }
}
