package ru.sbrf.cpri.agent.task.declarative;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.enums.FieldType;
import ru.sbrf.cpri.agent.task.spi.CollectedValues;
import ru.sbrf.cpri.agent.task.spi.FieldDefinition;
import ru.sbrf.cpri.agent.task.spi.FieldValue;
import ru.sbrf.cpri.agent.util.Templates;

/** Значения описания декларативных задач: поле, собранные значения и шаблон сообщения. */
class SpecValuesTest {

    @Test
    void fieldIsRequiredTextWithoutDependenciesUntilDescribedOtherwise() {
        FieldDefinition field = FieldDefinition.required("house", "дом");

        assertThat(field.getType()).isEqualTo(FieldType.TEXT);
        assertThat(field.isRequired()).isTrue();
        assertThat(field.isAcceptEarly()).isFalse();
        assertThat(field.getDependsOn()).isEmpty();
        assertThat(field.getOptionsSource()).isNull();
    }

    @Test
    void fieldWithersReturnChangedCopiesAndLeaveTheOriginalUntouched() {
        FieldDefinition original = FieldDefinition.optional("rooms", "число комнат");

        FieldDefinition changed = original.asNumber().acceptedEarly().dependingOn("house", "apartment").withOptions(values -> List.of());

        assertThat(original.getType()).isEqualTo(FieldType.TEXT);
        assertThat(original.isAcceptEarly()).isFalse();
        assertThat(changed.getType()).isEqualTo(FieldType.NUMBER);
        assertThat(changed.isRequired()).isFalse();
        assertThat(changed.isAcceptEarly()).isTrue();
        assertThat(changed.getDependsOn()).containsExactly("house", "apartment");
        assertThat(changed.getOptionsSource()).isNotNull();
        assertThat(changed.hasOptions()).isTrue();
        assertThat(original.hasOptions()).isFalse();
    }

    @Test
    void fieldValueSurvivesTheStateRoundTripAndPlainValueUsesTextAsLabel() {
        FieldValue option = FieldValue.of("h-12", "ул. Ленина, 12");

        assertThat(FieldValue.fromState(option.toState())).isEqualTo(option);
        assertThat(FieldValue.plain("8-900")).isEqualTo(FieldValue.of("8-900", "8-900"));
        assertThat(FieldValue.fromState("не карта")).isNull();
        assertThat(FieldValue.fromState(Map.of("label", "без id"))).isNull();
    }

    @Test
    void collectedValuesAnswerByFieldNameAndAreIndependentOfTheSource() {
        Map<String, FieldValue> source = new java.util.LinkedHashMap<>(Map.of("house", FieldValue.of("h-12", "Ленина, 12")));
        CollectedValues values = new CollectedValues(source);
        source.put("apartment", FieldValue.plain("5"));

        assertThat(values.has("house")).isTrue();
        assertThat(values.has("apartment")).isFalse();
        assertThat(values.value("house")).isEqualTo("h-12");
        assertThat(values.label("house")).isEqualTo("Ленина, 12");
        assertThat(values.value("nope")).isNull();
        assertThat(values.label("nope")).isNull();
        assertThat(values.names()).containsExactly("house");
    }

    @Test
    void collectedValuesWithAddsAValueWithoutChangingTheOriginal() {
        CollectedValues original = new CollectedValues(Map.of("house", FieldValue.plain("12")));

        CollectedValues extended = original.with("apartment", FieldValue.plain("5"));

        assertThat(original.has("apartment")).isFalse();
        assertThat(extended.names()).containsExactlyInAnyOrder("house", "apartment");
        assertThat(CollectedValues.empty().names()).isEmpty();
    }

    @Test
    void collectedValuesReadNumbersAndRejectText() {
        CollectedValues values = new CollectedValues(Map.of("rooms", FieldValue.plain("3"), "phone", FieldValue.plain("не число")));

        assertThat(values.number("rooms")).contains(new java.math.BigDecimal("3"));
        assertThat(values.number("phone")).isEmpty();
        assertThat(values.number("nope")).isEmpty();
    }

    @Test
    void templateReplacesPlaceholdersAndMarksUnknownOnes() {
        String text = Templates.render("Заявка {create.id}: {house}, кв. {apartment}", name -> Map.of("create.id", "17", "house", "Ленина").get(name));

        assertThat(text).isEqualTo("Заявка 17: Ленина, кв. —");
    }

    @Test
    void templateListsItsPlaceholders() {
        assertThat(Templates.placeholders("{a} и {b.c}, ещё раз {a}")).containsExactlyInAnyOrder("a", "b.c");
        assertThat(Templates.placeholders("без подстановок")).isEmpty();
        assertThat(Templates.placeholders(null)).isEqualTo(Set.of());
    }

    @Test
    void fieldNamesStartWithALetter() {
        assertThatThrownBy(() -> FieldDefinition.required("_pending", "служебное")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("_pending");
    }
}
