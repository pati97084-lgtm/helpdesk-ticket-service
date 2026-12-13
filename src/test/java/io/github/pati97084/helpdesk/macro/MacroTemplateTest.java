package io.github.pati97084.helpdesk.macro;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.pati97084.helpdesk.common.BusinessRuleException;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MacroTemplateTest {

    private static final Map<String, String> VALUES = Map.of(
            "customer.firstName", "Dana",
            "ticket.reference", "HD-7",
            "agent.name", "Alice");

    @Test
    void replacesPlaceholdersAndToleratesInnerSpaces() {
        String rendered = MacroTemplate.render("Hi {{ customer.firstName }}, about {{ticket.reference}}. {{agent.name}}",
                VALUES);

        assertThat(rendered).isEqualTo("Hi Dana, about HD-7. Alice");
    }

    @Test
    void textWithoutPlaceholdersIsUnchanged() {
        assertThat(MacroTemplate.render("Thanks for your patience!", VALUES)).isEqualTo("Thanks for your patience!");
        assertThat(MacroTemplate.placeholders("Single { brace } is fine")).isEmpty();
    }

    @Test
    void listsPlaceholdersInOrder() {
        assertThat(MacroTemplate.placeholders("{{agent.name}} / {{ticket.reference}} / {{agent.name}}"))
                .containsExactly("agent.name", "ticket.reference", "agent.name");
    }

    @Test
    void validationRejectsUnknownPlaceholders() {
        assertThatCode(() -> MacroTemplate.validate("Hello {{customer.name}}")).doesNotThrowAnyException();
        assertThatThrownBy(() -> MacroTemplate.validate("Order {{order.id}} for {{customer.name}}"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageStartingWith("Unknown placeholder(s): order.id.");
    }

    @Test
    void unclosedPlaceholdersAreRejected() {
        assertThatThrownBy(() -> MacroTemplate.validate("Hi {{customer.name"))
                .hasMessage("Placeholder starting at position 3 is not closed");
    }

    @Test
    void firstNameIsTheFirstWord() {
        assertThat(MacroService.firstName("Dana Scully")).isEqualTo("Dana");
        assertThat(MacroService.firstName("Cher")).isEqualTo("Cher");
    }
}
