package ru.sbrf.cpri.agent.task.inspection;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.task.inspection.llm.AskedStepExtractor;
import ru.sbrf.cpri.agent.task.inspection.llm.InspectionMatcher;
import ru.sbrf.cpri.agent.task.inspection.llm.MessageStructurer;
import ru.sbrf.cpri.agent.task.inspection.llm.ReplyInterpreter;
import ru.sbrf.cpri.agent.task.inspection.llm.ReplyInterpreter.Action;
import ru.sbrf.cpri.agent.task.inspection.llm.AskedQuestion;
import ru.sbrf.cpri.agent.task.inspection.llm.StepMatcher;
import ru.sbrf.cpri.agent.task.inspection.llm.StepSuggester;
import ru.sbrf.cpri.agent.task.inspection.llm.ValueMatcher;
import ru.sbrf.cpri.agent.task.inspection.model.Catalog;
import ru.sbrf.cpri.agent.task.inspection.model.Group;
import ru.sbrf.cpri.agent.task.inspection.model.Part;
import ru.sbrf.cpri.agent.task.inspection.model.Step;
import ru.sbrf.cpri.agent.client.dto.InspectionSummaryDto;
import ru.sbrf.cpri.agent.support.FakeInspections;
import ru.sbrf.cpri.agent.support.FakeLlm;
import ru.sbrf.cpri.agent.support.InspectionFixtures;

/** Стадии работы с моделью: что именно уходит модели и как разбирается её ответ. */
class InspectionLlmStagesTest {

    private final FakeLlm llm = new FakeLlm();
    private final Catalog catalog = InspectionFixtures.catalog();
    private final Step thickness = catalog.step("st-1");
    private final Step coating = catalog.step("st-2");
    private final Step comment = catalog.step("st-3");
    private final Step canopy = catalog.step("st-4");

    // ------------------------------------------------------------------ ValueMatcher

    @Test
    void digitsForNumericStepNeedNoModel() {
        Map<String, String> fits = new ValueMatcher(llm).match("12,50", List.of(thickness));

        assertThat(fits).containsEntry("st-1", "12.5");
        assertThat(llm.calls()).isEmpty();
    }

    @Test
    void numberNamedInWordsIsConvertedByModel() {
        llm.on("extract_number", Map.of("found", true, "number", 45));

        assertThat(new ValueMatcher(llm).match("сорок пять", List.of(thickness))).containsEntry("st-1", "45");
        llm.on("extract_number", Map.of("found", false));
        assertThat(new ValueMatcher(llm).match("много", List.of(thickness))).isEmpty();
    }

    @Test
    void selectValueIsMatchedToExactOptionOrRejected() {
        llm.on("match_option", Map.of("option", "бетон"));
        assertThat(new ValueMatcher(llm).match("бетонный", List.of(coating))).containsEntry("st-2", "Бетон");

        llm.on("match_option", Map.of("option", "unclear"));
        assertThat(new ValueMatcher(llm).match("паркет", List.of(coating))).isEmpty();
    }

    @Test
    void numberIsNotAnAnswerToAnOptionStepWithoutNumericOptions() {
        assertThat(new ValueMatcher(llm).match("10", List.of(coating))).isEmpty();
        assertThat(llm.count("match_option")).isZero();
    }

    @Test
    void textStepAcceptsValueOnlyWhenModelConfirmsItAnswersTheQuestion() {
        llm.on("match_value", Map.of("results", List.of(Map.of("step_id", "S1", "value", "всё хорошо"))));
        assertThat(new ValueMatcher(llm).match("всё хорошо", List.of(comment))).containsEntry("st-3", "всё хорошо");

        llm.on("match_value", Map.of("results", List.of(Map.of("step_id", "S1", "value", ""))));
        assertThat(new ValueMatcher(llm).match("всё хорошо", List.of(comment))).isEmpty();
        assertThat(new ValueMatcher(llm).match("  ", List.of(comment))).isEmpty();
    }

    // ------------------------------------------------------------------ StepMatcher

    @Test
    void stepMatcherReturnsStepsTheModelNamed() {
        llm.on("match_steps", Map.of("step_ids", List.of("S1")));

        List<Step> found = new StepMatcher(llm).candidates(Part.of("толщина 40", "толщина основания", null, "40", false), catalog);

        assertThat(found).containsExactly(thickness);
        assertThat(llm.calls().get(0).isMatching()).as("длинные списки сверяет отдельная модель").isTrue();
        assertThat(llm.calls().get(0).getUserText()).isEqualTo("Шаг назван как: «толщина основания»");
    }

    @Test
    void stepWithTheSameQuestionInAnotherGroupIsAlsoCandidate() {
        Catalog twin = new Catalog(List.of(
                new Group("g1", "Крыльцо", List.of(new Step("a", "g1", "Крыльцо", "Тип покрытия", thickness.getType(), null, List.of()))),
                new Group("g2", "Пандус", List.of(new Step("b", "g2", "Пандус", "Тип покрытия", thickness.getType(), null, List.of())))));
        llm.on("match_steps", Map.of("step_ids", List.of("S1")));

        List<Step> found = new StepMatcher(llm).candidates(Part.of("тип покрытия", "тип покрытия", null, null, false), twin);

        assertThat(found).extracting(Step::getId).containsExactly("a", "b");
    }

    @Test
    void modelListingAWholeGroupIsAFailureAndStepIsNotFound() {
        llm.on("match_steps", Map.of("step_ids", List.of("S1", "S2", "S3")));

        List<Step> found = new StepMatcher(llm).candidates(Part.of("что-то", "что-то", null, null, false), catalog);

        assertThat(found).isEmpty();
        assertThat(llm.count("match_steps")).as("один повторный запрос").isEqualTo(2);
    }

    @Test
    void namedGroupNarrowsCandidatesWhenItContainsTheStep() {
        llm.on("match_steps", Map.of("step_ids", List.of("S2", "S4")));
        llm.on("select_group", Map.of("group", "G2"));

        List<Step> found = new StepMatcher(llm).candidates(Part.of("покрытие в козырьке", "покрытие", "козырьке", null, false), catalog);

        assertThat(found).extracting(Step::getId).containsExactly("st-4");
    }

    @Test
    void groupWithoutTheStepKeepsCandidatesFromOtherGroups() {
        llm.on("match_steps", Map.of("step_ids", List.of("S1")));
        llm.on("select_group", Map.of("group", "G2"));

        List<Step> found = new StepMatcher(llm).candidates(Part.of("толщина в козырьке", "толщина основания", "козырьке", null, false), catalog);

        assertThat(found).extracting(Step::getId).containsExactly("st-1");
    }

    // ------------------------------------------------------------------ StepSuggester

    @Test
    void suggesterReturnsStepsTheModelFoundSimilarInItsOrder() {
        llm.on("suggest_steps", Map.of("step_ids", List.of("S2", "S1")));

        List<Step> found = new StepSuggester(llm).suggest(Part.of("толшина основы 40", "толшина основы", null, "40", false), catalog);

        assertThat(found).containsExactly(coating, thickness);
        assertThat(llm.calls().get(0).isMatching()).as("названия сверяет отдельная модель").isTrue();
        assertThat(llm.calls().get(0).getUserText()).isEqualTo("Шаг назван как: «толшина основы»");
        assertThat(llm.calls().get(0).getSystemPrompt()).contains("опечат").contains("распознавани").contains(thickness.getQuestion());
    }

    @Test
    void suggesterTakesTheWholePhraseWhenNoStepWasNamed() {
        llm.on("suggest_steps", Map.of("step_ids", List.of("S3")));

        new StepSuggester(llm).suggest(Part.of("камент всё хорошо", null, null, "всё хорошо", false), catalog);

        assertThat(llm.calls().get(0).getUserText()).isEqualTo("Фраза пользователя: «камент всё хорошо»\nЗначение: «всё хорошо»");
    }

    @Test
    void suggesterDropsUnknownAndRepeatedNumbersAndKeepsAtMostFive() {
        Catalog big = catalogOf(7);
        llm.on("suggest_steps", Map.of("step_ids", List.of("S7", "S1", "S1", "S99", "S2", "S3", "S4", "S5", "S6")));

        List<Step> found = new StepSuggester(llm).suggest(Part.of("что-то", "что-то", null, null, false), big);

        assertThat(found).extracting(Step::getId).containsExactly("s7", "s1", "s2", "s3", "s4");
        assertThat(found).hasSize(StepSuggester.MAX_SUGGESTIONS);
    }

    @Test
    void suggesterFindsNothingWhenModelNamedNothingOrSaidNothingIsSimilar() {
        assertThat(new StepSuggester(llm).suggest(Part.of("дерево", "дерево", null, null, false), catalog)).as("модель не ответила").isEmpty();

        llm.on("suggest_steps", Map.of("step_ids", List.of()));
        assertThat(new StepSuggester(llm).suggest(Part.of("дерево", "дерево", null, null, false), catalog)).as("ничего не похоже").isEmpty();
    }

    private Catalog catalogOf(int stepCount) {
        List<Step> steps = java.util.stream.IntStream.rangeClosed(1, stepCount)
                .mapToObj(i -> new Step("s" + i, "g1", "Крыльцо", "Вопрос " + i, thickness.getType(), null, List.of())).toList();
        return new Catalog(List.of(new Group("g1", "Крыльцо", steps)));
    }

    // ------------------------------------------------------------------ MessageStructurer

    @Test
    void missedFragmentsAreStructuredAgainAndDuplicatesAreDropped() {
        llm.on("structure_message", call -> call.getUserText().equals("толщина 40, комментарий ок")
                ? Map.of("items", List.of(Map.of("fragment", "толщина 40", "step", "толщина", "value", "40", "change_existing", false)))
                : Map.of("items", List.of(
                        Map.of("fragment", "толщина 40", "step", "толщина", "value", "40", "change_existing", false),
                        Map.of("fragment", "комментарий ок", "step", "комментарий", "value", "ок", "change_existing", false))));
        llm.on("find_missed", Map.of("missed", List.of(" комментарий ок ")));

        List<Part> parts = new MessageStructurer(llm).structure("толщина 40, комментарий ок", catalog);

        assertThat(parts).extracting(Part::getFragment).containsExactly("толщина 40", "комментарий ок");
        assertThat(parts.get(1).getStepMention()).isEqualTo("комментарий");
    }

    @Test
    void emptyAnswerMeansNoParts() {
        assertThat(new MessageStructurer(llm).structure("привет", catalog)).isEmpty();
    }

    @Test
    void changeExistingFlagAndMissingFragmentAreRead() {
        llm.on("structure_message", Map.of("items", List.of(Map.of("step", "толщина", "value", "50", "change_existing", true, "group", "крыльцо"))));
        llm.on("find_missed", Map.of("missed", List.of()));

        Part part = new MessageStructurer(llm).structure("исправь толщину на 50", catalog).get(0);

        assertThat(part.isChangeExisting()).isTrue();
        assertThat(part.getFragment()).isEqualTo("толщина 50");
        assertThat(part.getGroupMention()).isEqualTo("крыльцо");
    }

    /** Вопрос «какие есть варианты» значения не содержит; обрывок JSON, который модель вернула вместо него, значением не считается. */
    @Test
    void brokenJsonInAFieldMeansThatFieldWasNotNamed() {
        String question = "Какие есть состояния несущих конструкций кровли?";
        llm.on("structure_message", Map.of("items", List.of(Map.of("fragment", question, "step", "состояние несущих конструкций кровли",
                "value", "spreading\n        }\n    ]\n}", "change_existing", false))));
        llm.on("find_missed", Map.of("missed", List.of()));

        Part part = new MessageStructurer(llm).structure(question, catalog).get(0);

        assertThat(part.getStepMention()).isEqualTo("состояние несущих конструкций кровли");
        assertThat(part.getValue()).isNull();
    }

    /** Если значение обязательно, то на фразу без значения модель вынуждена его выдумывать (или ломать ответ). */
    @Test
    @SuppressWarnings("unchecked")
    void valueIsNotRequiredInTheStructureSchema() {
        llm.on("structure_message", Map.of("items", List.of()));
        llm.on("find_missed", Map.of("missed", List.of()));

        new MessageStructurer(llm).structure("какие есть варианты", catalog);

        Map<String, Object> properties = (Map<String, Object>) llm.calls().get(0).getFunction().getParameters().get("properties");
        Map<String, Object> item = (Map<String, Object>) ((Map<String, Object>) properties.get("items")).get("items");
        assertThat((List<String>) item.get("required")).contains("fragment", "step", "change_existing").doesNotContain("value");
        assertThat((Map<String, Object>) item.get("properties")).containsKey("value");
    }

    @Test
    void partWithoutValueKeyHasNoValue() {
        llm.on("structure_message", Map.of("items", List.of(Map.of("fragment", "варианты типа покрытия", "step", "тип покрытия", "change_existing", false))));
        llm.on("find_missed", Map.of("missed", List.of()));

        Part part = new MessageStructurer(llm).structure("варианты типа покрытия", catalog).get(0);

        assertThat(part.getValue()).isNull();
    }

    // ------------------------------------------------------------------ AskedStepExtractor

    @Test
    @SuppressWarnings("unchecked")
    void askedStepIsTheStepTheUserNamedInTheQuestion() {
        llm.on("extract_asked_step", Map.of("step", "тип покрытия", "group", "крыльцо"));

        Part part = new AskedStepExtractor(llm).extract("Какие бывают типы покрытия на крыльце?", catalog).orElseThrow();

        assertThat(part.getStepMention()).isEqualTo("тип покрытия");
        assertThat(part.getGroupMention()).isEqualTo("крыльцо");
        assertThat(part.getValue()).isNull();
        var call = llm.calls().get(0);
        assertThat(call.getSystemPrompt()).contains("Группа «Крыльцо»:").contains("- Укажите толщину основания").contains("- Тип покрытия козырька");
        assertThat((List<String>) call.getFunction().getParameters().get("required")).as("шаг может быть не назван").isEmpty();
    }

    @Test
    void askedStepIsAbsentWhenModelNamedNothingOrReturnedDebris() {
        llm.on("extract_asked_step", Map.of());
        assertThat(new AskedStepExtractor(llm).extract("Какие есть варианты?", catalog)).isEmpty();

        llm.on("extract_asked_step", Map.of("step", ",\n            "));
        assertThat(new AskedStepExtractor(llm).extract("Какие бывают материалы?", catalog)).isEmpty();

        llm.on("extract_asked_step", Map.of("step", "spreading\n }\n]\n}"));
        assertThat(new AskedStepExtractor(llm).extract("Какие бывают материалы?", catalog)).isEmpty();
    }

    @Test
    void multiLineCommentIsStillAValue() {
        llm.on("structure_message", Map.of("items", List.of(Map.of("fragment", "комментарий: трещина\nна ступенях", "step", "комментарий",
                "value", "трещина\nна ступенях", "change_existing", false))));
        llm.on("find_missed", Map.of("missed", List.of()));

        Part part = new MessageStructurer(llm).structure("комментарий: трещина\nна ступенях", catalog).get(0);

        assertThat(part.getValue()).isEqualTo("трещина\nна ступенях");
    }

    // ------------------------------------------------------------------ InspectionMatcher

    @Test
    void inspectionMatcherReturnsNamedInspectionOrNothing() {
        List<InspectionSummaryDto> list = FakeInspections.defaultInspections();
        llm.on("select_inspection", Map.of("inspection", "I1"));
        assertThat(new InspectionMatcher(llm).match("Крыльцо", list)).map(InspectionSummaryDto::getId).contains("insp-1");

        llm.on("select_inspection", Map.of("inspection", "unclear"));
        assertThat(new InspectionMatcher(llm).match("что-то", list)).isEqualTo(Optional.empty());
        llm.on("select_inspection", Map.of("inspection", "I9"));
        assertThat(new InspectionMatcher(llm).match("что-то", list)).isEmpty();
    }

    // ------------------------------------------------------------------ ReplyInterpreter

    @Test
    void chooseStepOffersChooseRenameSkipAndUnclearButNeverOther() {
        AskedQuestion asked = new AskedQuestion(ClarificationKinds.CHOOSE_STEP, "Какой шаг?", "покрытие", null, List.of(coating, canopy));
        AskedQuestion none = new AskedQuestion(ClarificationKinds.CHOOSE_STEP, "Не нашёл", "цвет", null, List.of());
        AskedQuestion value = new AskedQuestion(ClarificationKinds.ASK_OPTION, "Выберите", "паркет", coating, List.of());

        assertThat(ReplyInterpreter.actionsFor(asked)).containsExactly(Action.CHOOSE, Action.RENAME, Action.SKIP, Action.UNCLEAR);
        assertThat(ReplyInterpreter.actionsFor(none)).containsExactly(Action.RENAME, Action.SKIP, Action.UNCLEAR);
        assertThat(ReplyInterpreter.actionsFor(value)).containsExactly(Action.VALUE, Action.SKIP, Action.UNCLEAR);
    }

    @Test
    void interpreterReadsChosenStepGroupAndValue() {
        llm.on("interpret_reply", Map.of("action", "choose", "step_id", "S2", "group", "Козырёк", "value", "бетон"));
        AskedQuestion asked = new AskedQuestion(ClarificationKinds.CHOOSE_STEP, "Какой шаг?", "покрытие", null, List.of(coating, canopy));

        var reply = new ReplyInterpreter(llm).interpret("второй", asked);

        assertThat(reply.getAction()).isEqualTo(Action.CHOOSE);
        assertThat(reply.getStep()).isEqualTo(canopy);
        assertThat(reply.getGroup()).isEqualTo("Козырёк");
        assertThat(reply.getValue()).isEqualTo("бетон");
        assertThat(llm.calls().get(0).getSystemPrompt()).contains("Шаги, которые показали пользователю").contains("S2 / Козырёк");
    }

    @Test
    void valueAnswerWithoutExtractedValueUsesTheWholeReplyAndForbiddenActionIsUnclear() {
        AskedQuestion asked = new AskedQuestion(ClarificationKinds.ASK_TEXT, "Назовите", "комментарий", comment, List.of());
        llm.on("interpret_reply", Map.of("action", "value"));
        assertThat(new ReplyInterpreter(llm).interpret("  всё в порядке ", asked).getValue()).isEqualTo("всё в порядке");

        llm.on("interpret_reply", Map.of("action", "choose"));
        assertThat(new ReplyInterpreter(llm).interpret("второй", asked).getAction()).isEqualTo(Action.UNCLEAR);
        llm.on("interpret_reply", Map.of());
        assertThat(new ReplyInterpreter(llm).interpret("второй", asked).getAction()).isEqualTo(Action.UNCLEAR);
    }
}
