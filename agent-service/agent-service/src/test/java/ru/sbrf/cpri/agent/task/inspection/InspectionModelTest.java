package ru.sbrf.cpri.agent.task.inspection;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.task.inspection.llm.StepListing;
import ru.sbrf.cpri.agent.task.inspection.model.AnswerType;
import ru.sbrf.cpri.agent.task.inspection.model.Catalog;
import ru.sbrf.cpri.agent.task.inspection.model.Group;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionBatch;
import ru.sbrf.cpri.agent.task.inspection.model.Part;
import ru.sbrf.cpri.agent.task.inspection.model.Step;
import ru.sbrf.cpri.agent.support.InspectionFixtures;

class InspectionModelTest {

    private final Catalog catalog = InspectionFixtures.catalog();

    @Test
    void catalogIsLoadedFromServiceDataWithTypesUnitsAndOrderedOptions() {
        assertThat(catalog.groups()).extracting(Group::getName).containsExactly("Крыльцо", "Козырёк");
        assertThat(catalog.size()).isEqualTo(4);
        Step thickness = catalog.step("st-1");
        assertThat(thickness.getType()).isEqualTo(AnswerType.NUMBER);
        assertThat(thickness.getUnit()).isEqualTo("мм");
        assertThat(catalog.step("st-2").getOptions()).containsExactly("Плитка", "Бетон");
        assertThat(catalog.step("st-3").getType()).isEqualTo(AnswerType.TEXT);
        assertThat(catalog.step(null)).isNull();
        assertThat(catalog.group("g-2").getName()).isEqualTo("Козырёк");
        assertThat(catalog.steps()).hasSize(4);
    }

    @Test
    void catalogSurvivesSavingToSessionStateAndBack() {
        Catalog restored = Catalog.fromState(catalog.toState());

        assertThat(restored.groups()).isEqualTo(catalog.groups());
        assertThat(restored.step("st-2")).isEqualTo(catalog.step("st-2"));
        assertThat(Catalog.fromState(null).size()).isZero();
    }

    @Test
    void stepAcceptsOnlyValuesOfItsType() {
        Step number = catalog.step("st-1");
        Step select = catalog.step("st-2");
        Step text = catalog.step("st-3");

        assertThat(number.accepts("40")).isTrue();
        assertThat(number.accepts("12,5")).isTrue();
        assertThat(number.accepts("сорок")).isFalse();
        assertThat(select.accepts("Плитка")).isTrue();
        assertThat(select.accepts("плитка")).as("в шаг пишется точный текст варианта").isFalse();
        assertThat(text.accepts("что угодно")).isTrue();
        assertThat(text.accepts("  ")).isFalse();
        assertThat(text.accepts(null)).isFalse();
    }

    @Test
    void answerTypeMapsServiceValuesAndTreatsSelectWithoutOptionsAsText() {
        assertThat(AnswerType.of("select", List.of("a"))).isEqualTo(AnswerType.SELECT);
        assertThat(AnswerType.of("select", List.of())).isEqualTo(AnswerType.TEXT);
        assertThat(AnswerType.of("number", List.of())).isEqualTo(AnswerType.NUMBER);
        assertThat(AnswerType.of("date", List.of())).isEqualTo(AnswerType.DATE);
        assertThat(AnswerType.of(null, List.of())).isEqualTo(AnswerType.TEXT);
        assertThat(AnswerType.values()).extracting(AnswerType::label).doesNotContainNull();
    }

    @Test
    void groupIsCompleteOnlyWhenEveryStepIsFilled() {
        Group first = catalog.group("g-1");

        assertThat(Catalog.isComplete(first, java.util.Set.of("st-1", "st-2"))).isFalse();
        assertThat(Catalog.isComplete(first, java.util.Set.of("st-1", "st-2", "st-3"))).isTrue();
    }

    @Test
    void partRoundTripsThroughItemPayload() {
        Part part = new Part("толщина 40", "толщина", null, "40", true, "st-1", 2);

        Part restored = Part.fromPayload(part.toPayload());

        assertThat(restored).isEqualTo(part);
        assertThat(part.mention()).isEqualTo("толщина");
        assertThat(Part.of("фраза", null, null, null, false).mention()).isEqualTo("фраза");
        assertThat(part.withAttempts(5).getAttempts()).isEqualTo(5);
    }

    @Test
    void batchAccumulatesWithoutChangingTheOriginal() {
        InspectionBatch empty = new InspectionBatch(Map.of(), List.of(), List.of(), List.of());

        InspectionBatch changed = empty.withSaved("st-1", "40").withSkipped("цвет").withNotice("заметка").withCompleted(List.of("Крыльцо"));

        assertThat(empty.getSaved()).isEmpty();
        assertThat(changed.getSaved()).containsEntry("st-1", "40");
        assertThat(changed.getSkipped()).containsExactly("цвет");
        assertThat(changed.toState()).containsKeys("saved", "skipped", "notices", "completed");
        assertThat(InspectionBatch.empty().get("saved")).isEqualTo(Map.of());
    }

    @Test
    void stepListingRendersAliasesGroupsAndTypes() {
        StepListing listing = new StepListing(catalog.steps());

        assertThat(listing.aliases()).containsExactly("S1", "S2", "S3", "S4");
        assertThat(listing.step("S2").getId()).isEqualTo("st-2");
        assertThat(listing.render()).contains("- S1 / Крыльцо: \"Укажите толщину основания\" (тип: число; единица измерения: мм)")
                .contains("варианты: Плитка; Бетон");
        assertThat(listing.renderNames()).startsWith("Группа «Крыльцо»:\n- S1: Укажите толщину основания\n")
                .contains("Группа «Козырёк»:\n- S4: Тип покрытия козырька");
        assertThat(new StepListing(List.of()).isEmpty()).isTrue();
    }
}
