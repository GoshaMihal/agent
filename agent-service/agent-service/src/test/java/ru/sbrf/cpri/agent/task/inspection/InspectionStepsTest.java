package ru.sbrf.cpri.agent.task.inspection;

import static org.assertj.core.api.Assertions.assertThat;
import static ru.sbrf.cpri.agent.support.InspectionFixtures.ctx;
import static ru.sbrf.cpri.agent.support.InspectionFixtures.resultsOf;
import static ru.sbrf.cpri.agent.support.InspectionFixtures.view;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.task.inspection.llm.AskedStepExtractor;
import ru.sbrf.cpri.agent.task.inspection.llm.InspectionMatcher;
import ru.sbrf.cpri.agent.task.inspection.llm.MessageStructurer;
import ru.sbrf.cpri.agent.task.inspection.llm.StepMatcher;
import ru.sbrf.cpri.agent.task.inspection.llm.StepSuggester;
import ru.sbrf.cpri.agent.task.inspection.llm.ValueMatcher;
import ru.sbrf.cpri.agent.task.inspection.model.Catalog;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionBatch;
import ru.sbrf.cpri.agent.task.inspection.model.Part;
import ru.sbrf.cpri.agent.task.inspection.steps.FinishInspectionStep;
import ru.sbrf.cpri.agent.task.inspection.steps.LoadCatalogStep;
import ru.sbrf.cpri.agent.task.inspection.steps.ResolveStepStep;
import ru.sbrf.cpri.agent.task.inspection.steps.ResolveValueStep;
import ru.sbrf.cpri.agent.task.inspection.steps.SelectInspectionStep;
import ru.sbrf.cpri.agent.task.inspection.steps.StepOptionsStep;
import ru.sbrf.cpri.agent.task.inspection.steps.StructureSplitStep;
import ru.sbrf.cpri.agent.task.inspection.steps.SummarizeStep;
import ru.sbrf.cpri.agent.task.inspection.steps.WriteStep;
import ru.sbrf.cpri.agent.client.dto.InspectionSummaryDto;
import ru.sbrf.cpri.agent.support.FakeInspections;
import ru.sbrf.cpri.agent.support.FakeLlm;
import ru.sbrf.cpri.agent.task.spi.NegativeStepOutcome;
import ru.sbrf.cpri.agent.task.spi.OkStepOutcome;
import ru.sbrf.cpri.agent.task.spi.SessionStateView;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;
import ru.sbrf.cpri.agent.task.spi.StepResults;

/** Функции шагов обследования: что возвращает каждый шаг и что он записывает в состояние. */
@SuppressWarnings("unchecked")
class InspectionStepsTest {

    private final FakeLlm llm = new FakeLlm();
    private final FakeInspections backend = new FakeInspections();
    private final InspectionTexts texts = new InspectionTexts();
    private final InspectionBatch emptyBatch = new InspectionBatch(Map.of(), List.of(), List.of(), List.of());

    private final ResolveStepStep resolveStep = new ResolveStepStep(new StepMatcher(llm), new StepSuggester(llm), new ValueMatcher(llm));
    private final ResolveValueStep resolveValue = new ResolveValueStep(new ValueMatcher(llm));
    private final WriteStep write = new WriteStep(backend, texts);
    private final SummarizeStep summarize = new SummarizeStep(texts);

    @BeforeEach
    void noRealWork() {
        backend.reset();
    }

    private StepContext itemCtx(Part part, SessionStateView state, StepResults results) {
        return ctx("текст", state, part.toPayload(), 0, results);
    }

    private static Part part(String fragment, String step, String value) {
        return Part.of(fragment, step, null, value, false);
    }

    // ------------------------------------------------------------------ этап 1

    @Test
    void selectInspectionReturnsStatePatchWithTheChosenInspection() {
        llm.on("select_inspection", Map.of("inspection", "I1"));

        OkStepOutcome ok = (OkStepOutcome) new SelectInspectionStep(backend, new InspectionMatcher(llm)).execute(ctx("Крыльцо", view(Map.of())));

        assertThat(ok.getStatePatch()).containsEntry("inspectionId", "insp-1").containsEntry("inspectionName", "Крыльцо").containsEntry("scenarioId", "sc-1");
    }

    @Test
    void selectInspectionIsNegativeWhenThereIsNothingToChooseOrNothingMatches() {
        SelectInspectionStep step = new SelectInspectionStep(backend, new InspectionMatcher(llm));
        backend.setInspections(List.of());
        assertThat(((NegativeStepOutcome) step.execute(ctx("x", view(Map.of())))).getKind()).isEqualTo(InspectionSteps.NO_INSPECTIONS);

        backend.setInspections(List.of(new InspectionSummaryDto("i1", "Подъезд", "", "сц", "s1")));
        llm.on("select_inspection", Map.of("inspection", "unclear"));
        NegativeStepOutcome negative = (NegativeStepOutcome) step.execute(ctx("x", view(Map.of())));
        assertThat(negative.getKind()).isEqualTo(InspectionSteps.INSPECTION_NOT_FOUND);
        assertThat(negative.getPayload()).containsEntry("names", List.of("Подъезд"));
    }

    @Test
    void loadCatalogReportsHowManyStepsAreAlreadyFilled() {
        backend.preset("st-1", "40");
        LoadCatalogStep step = new LoadCatalogStep(new CatalogLoader(backend), backend, texts);

        OkStepOutcome ok = (OkStepOutcome) step.execute(ctx("x", view(Map.of())));

        assertThat(ok.getData().get("reply").toString()).startsWith("Продолжаем обследование «Крыльцо». Уже заполнено шагов: 1 из 4.");
        assertThat(ok.getStatePatch()).containsKeys("catalog", "fill/filled", "fill/savedAll", "fill/announced", "fill/batch");
        assertThat(((Map<String, Object>) ok.getStatePatch().get("fill/filled"))).containsEntry("st-1", "40");
    }

    // ------------------------------------------------------------------ разбиение и разбор части

    @Test
    void structureSplitCreatesOneItemPerPartAndStartsFreshBatch() {
        llm.on("structure_message", Map.of("items", List.of(
                Map.of("fragment", "а", "step", "толщина", "value", "1", "change_existing", false),
                Map.of("fragment", "б", "step", "комментарий", "value", "2", "change_existing", false))));
        llm.on("find_missed", Map.of("missed", List.of()));

        OkStepOutcome ok = (OkStepOutcome) new StructureSplitStep(new MessageStructurer(llm)).execute(ctx("а, б", view(Map.of())));

        assertThat(ok.getItems()).extracting("kind").containsExactly("part", "part");
        assertThat(Part.fromPayload(ok.getItems().get(1).getPayload()).getFragment()).isEqualTo("б");
        assertThat(ok.getStatePatch()).containsKey("batch");
    }

    @Test
    void stepChosenByUserEarlierIsNotSearchedAgain() {
        Part chosen = new Part("фраза", "шаг", null, "40", false, "st-1", 1);

        OkStepOutcome ok = (OkStepOutcome) resolveStep.execute(itemCtx(chosen, view(Map.of()), StepResults.empty()));

        assertThat(ok.getData()).containsEntry("stepId", "st-1");
        assertThat(llm.calls()).isEmpty();
    }

    @Test
    void resolveStepIsNegativeWhenNothingMatchesAndNothingIsSimilar() {
        StepOutcome out = resolveStep.execute(itemCtx(part("цвет", "цвет стен", "синий"), view(Map.of()), StepResults.empty()));

        NegativeStepOutcome negative = (NegativeStepOutcome) out;
        assertThat(negative.getKind()).isEqualTo(InspectionSteps.STEP_NOT_FOUND);
        assertThat(negative.getPayload()).doesNotContainKey("candidates");
        assertThat(llm.count("suggest_steps")).as("после промаха похожие всё же искали").isEqualTo(1);
    }

    @Test
    void resolveStepOffersSimilarStepsWhenNoStepMatchesExactly() {
        llm.on("suggest_steps", Map.of("step_ids", List.of("S1", "S2")));

        StepOutcome out = resolveStep.execute(itemCtx(part("толшина основы 40", "толшина основы", "40"), view(Map.of()), StepResults.empty()));

        NegativeStepOutcome negative = (NegativeStepOutcome) out;
        assertThat(negative.getKind()).isEqualTo(InspectionSteps.STEP_NOT_FOUND);
        assertThat(negative.getPayload()).containsEntry("candidates", List.of("st-1", "st-2"));
    }

    @Test
    void similarStepsAreNotSearchedWhenTheNameMatchedOrWasAlreadyChosen() {
        llm.on("match_steps", Map.of("step_ids", List.of("S3")));
        resolveStep.execute(itemCtx(part("комментарий ок", "комментарий", "ок"), view(Map.of()), StepResults.empty()));
        resolveStep.execute(itemCtx(new Part("фраза", "шаг", null, "40", false, "st-1", 1), view(Map.of()), StepResults.empty()));

        assertThat(llm.count("suggest_steps")).isZero();
    }

    @Test
    void singleCandidateIsTakenWithoutLookingAtTheValue() {
        llm.on("match_steps", Map.of("step_ids", List.of("S3")));

        OkStepOutcome ok = (OkStepOutcome) resolveStep.execute(itemCtx(part("комментарий ок", "комментарий", "ок"), view(Map.of()), StepResults.empty()));

        assertThat(ok.getData()).containsEntry("stepId", "st-3").doesNotContainKey("value");
    }

    @Test
    void severalCandidatesAreResolvedByValueThenByWhichStepIsFilled() {
        llm.on("match_steps", Map.of("step_ids", List.of("S2", "S4")));
        // Значение «подходит» обоим шагам выбора.
        llm.on("match_option", call -> Map.of("option", call.getSystemPrompt().contains("Металлочерепица") ? "Профнастил" : "Бетон"));
        Part part = part("покрытие бетон", "покрытие", "бетон");

        StepOutcome bothFit = resolveStep.execute(itemCtx(part, view(Map.of()), StepResults.empty()));
        assertThat(((NegativeStepOutcome) bothFit).getKind()).isEqualTo(InspectionSteps.STEP_AMBIGUOUS);
        assertThat(((NegativeStepOutcome) bothFit).getPayload()).containsEntry("candidates", List.of("st-2", "st-4"));

        OkStepOutcome preferUnfilled = (OkStepOutcome) resolveStep.execute(itemCtx(part, view(Map.of("st-2", "Плитка")), StepResults.empty()));
        assertThat(preferUnfilled.getData()).containsEntry("stepId", "st-4").containsEntry("value", "Профнастил");

        Part change = new Part("поменяй покрытие на бетон", "покрытие", null, "бетон", true, null, 0);
        OkStepOutcome preferFilled = (OkStepOutcome) resolveStep.execute(itemCtx(change, view(Map.of("st-2", "Плитка")), StepResults.empty()));
        assertThat(preferFilled.getData()).containsEntry("stepId", "st-2");
    }

    @Test
    void onlyOneStepFitsSoItIsChosenWithItsMatchedValue() {
        llm.on("match_steps", Map.of("step_ids", List.of("S2", "S4")));
        llm.on("match_option", call -> Map.of("option", call.getSystemPrompt().contains("Металлочерепица") ? "unclear" : "Бетон"));

        OkStepOutcome ok = (OkStepOutcome) resolveStep.execute(itemCtx(part("покрытие бетон", "покрытие", "бетон"), view(Map.of()), StepResults.empty()));

        assertThat(ok.getData()).containsEntry("stepId", "st-2").containsEntry("value", "Бетон");
    }

    @Test
    void ambiguousCandidatesAreNarrowedToUnfilledOnesForTheOffer() {
        llm.on("match_steps", Map.of("step_ids", List.of("S2", "S4")));
        // Значение не подходит ни к одному: предлагается незаполненный шаг, он единственный — берём его без вопроса.
        llm.on("match_option", Map.of("option", "unclear"));

        StepOutcome out = resolveStep.execute(itemCtx(part("покрытие паркет", "покрытие", "паркет"), view(Map.of("st-2", "Плитка")), StepResults.empty()));

        assertThat(((OkStepOutcome) out).getData()).containsEntry("stepId", "st-4");
    }

    @Test
    void resolveValueUsesPreMatchedValueOrAsksTheModelAndRejectsUnfit() {
        Part part = part("покрытие бетон", "покрытие", "бетон");
        StepResults preMatched = resultsOf("resolve_step", 0, Map.of("stepId", "st-2", "value", "Бетон"));
        OkStepOutcome ok = (OkStepOutcome) resolveValue.execute(itemCtx(part, view(Map.of()), preMatched));
        assertThat(ok.getData()).containsEntry("stepId", "st-2").containsEntry("value", "Бетон");
        assertThat(llm.calls()).isEmpty();

        llm.on("match_option", Map.of("option", "Бетон"));
        StepResults plain = resultsOf("resolve_step", 0, Map.of("stepId", "st-2"));
        assertThat(((OkStepOutcome) resolveValue.execute(itemCtx(part, view(Map.of()), plain))).getData()).containsEntry("value", "Бетон");

        llm.on("match_option", Map.of("option", "unclear"));
        NegativeStepOutcome unfit = (NegativeStepOutcome) resolveValue.execute(itemCtx(part, view(Map.of()), plain));
        assertThat(unfit.getKind()).isEqualTo(InspectionSteps.VALUE_UNFIT);
        assertThat(unfit.getPayload()).containsEntry("stepId", "st-2");
    }

    // ------------------------------------------------------------------ запись

    private StepContext writeCtx(Part part, Map<String, String> filled, String stepId, String value) {
        return itemCtx(part, view(filled), resultsOf("resolve_value", 0, Map.of("stepId", stepId, "value", value)));
    }

    @Test
    void writeSendsPutWithIdempotencyKeyAndPatchesFilledSavedAndBatch() {
        OkStepOutcome ok = (OkStepOutcome) write.execute(writeCtx(part("толщина 40", "толщина", "40"), Map.of(), "st-1", "40"));

        assertThat(backend.putLog()).containsExactly("st-1=40 [key-1]");
        assertThat(ok.getData()).containsEntry("written", true).containsEntry("stepId", "st-1").containsEntry("value", "40");
        assertThat((Map<String, Object>) ok.getStatePatch().get("filled")).containsEntry("st-1", "40");
        assertThat((Map<String, Object>) ok.getStatePatch().get("savedAll")).containsEntry("st-1", "40");
        assertThat((Map<String, Object>) ((Map<String, Object>) ok.getStatePatch().get("batch")).get("saved")).containsEntry("st-1", "40");
    }

    @Test
    void writingTheSameValueAgainDoesNotCallTheServiceButStaysIdempotent() {
        OkStepOutcome ok = (OkStepOutcome) write.execute(writeCtx(part("толщина 40", "толщина", "40"), Map.of("st-1", "40"), "st-1", "40"));

        assertThat(backend.putLog()).isEmpty();
        assertThat(ok.getData()).containsEntry("written", true);
    }

    @Test
    void filledStepIsNotOverwrittenWithoutExplicitRequestButNoticeIsAdded() {
        OkStepOutcome ok = (OkStepOutcome) write.execute(writeCtx(part("толщина 50", "толщина", "50"), Map.of("st-1", "40"), "st-1", "50"));

        assertThat(backend.putLog()).isEmpty();
        assertThat(ok.getData()).containsEntry("written", false);
        assertThat((List<Object>) ((Map<String, Object>) ok.getStatePatch().get("batch")).get("notices")).singleElement().asString().contains("уже заполнен: «40»");
    }

    @Test
    void explicitChangeOverwritesFilledStep() {
        Part change = new Part("поменяй толщину на 50", "толщина", null, "50", true, null, 0);

        write.execute(writeCtx(change, Map.of("st-1", "40"), "st-1", "50"));

        assertThat(backend.putLog()).containsExactly("st-1=50 [key-1]");
    }

    @Test
    void writeFailureIsATechnicalFailureSoTheStepWillBeRetried() {
        backend.failNextPuts(1);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> write.execute(writeCtx(part("толщина 40", "толщина", "40"), Map.of(), "st-1", "40")))
                .isInstanceOf(RuntimeException.class);
    }

    // ------------------------------------------------------------------ итог

    @Test
    void summarizeAnnouncesNewlyCompleteGroupOnlyOnce() {
        InspectionBatch batch = new InspectionBatch(Map.of("st-3", "ок"), List.of(), List.of(), List.of());
        Map<String, String> filled = Map.of("st-1", "40", "st-2", "Плитка", "st-3", "ок");

        OkStepOutcome first = (OkStepOutcome) summarize.execute(ctx("x", view(filled, batch, null)));

        assertThat(first.getData().get("reply").toString()).startsWith("Записал:\n— Комментарий: ок");
        assertThat((List<Object>) ((Map<String, Object>) first.getStatePatch().get("batch")).get("completed")).containsExactly("Крыльцо");
        assertThat((List<Object>) first.getStatePatch().get("announced")).containsExactly("g-1");

        Map<String, Map<String, Object>> data = new LinkedHashMap<>();
        data.put("select_inspection", ru.sbrf.cpri.agent.support.InspectionFixtures.selectData(Catalog.fromState(ru.sbrf.cpri.agent.support.InspectionFixtures.catalog().toState())));
        data.put("fill", ru.sbrf.cpri.agent.support.InspectionFixtures.fillData(filled, batch, List.of("g-1"), Map.of()));
        SessionStateView alreadyAnnounced = new SessionStateView("fill", ru.sbrf.cpri.agent.enums.StageState.ACTIVE, data, null);
        OkStepOutcome second = (OkStepOutcome) summarize.execute(ctx("x", alreadyAnnounced));
        assertThat((List<Object>) ((Map<String, Object>) second.getStatePatch().get("batch")).get("completed")).isEmpty();
    }

    // ------------------------------------------------------------------ вопрос про варианты

    private final StepOptionsStep stepOptions = new StepOptionsStep(new AskedStepExtractor(llm), new StepMatcher(llm), texts);

    private String optionsReply(String question) {
        return (String) ((OkStepOutcome) stepOptions.execute(ctx(question, view(Map.of())))).getData().get("reply");
    }

    private void modelNamesStep(String mention, String... aliases) {
        llm.on("extract_asked_step", Map.of("step", mention));
        llm.on("match_steps", Map.of("step_ids", List.of(aliases)));
    }

    @Test
    void optionsQuestionListsTheOptionsOfASelectStep() {
        modelNamesStep("тип покрытия", "S2");

        assertThat(optionsReply("Какие есть варианты у типа покрытия?")).isEqualTo("Для шага «Тип покрытия» (группа «Крыльцо») варианты: Плитка; Бетон.");
    }

    @Test
    void optionsQuestionAboutOtherAnswerTypesSaysWhatIsExpected() {
        modelNamesStep("толщина основания", "S1");
        assertThat(optionsReply("Что указать в толщине основания?")).isEqualTo("Для шага «Укажите толщину основания» (группа «Крыльцо») нужно число (мм).");

        modelNamesStep("комментарий", "S3");
        assertThat(optionsReply("Что писать в комментарии?")).isEqualTo("Для шага «Комментарий» (группа «Крыльцо») ответ — произвольный текст.");
    }

    @Test
    void optionsQuestionAboutSeveralSimilarStepsAnswersForEach() {
        modelNamesStep("тип покрытия", "S2", "S4");

        assertThat(optionsReply("Какие бывают типы покрытия?")).isEqualTo("Для шага «Тип покрытия» (группа «Крыльцо») варианты: Плитка; Бетон.\n"
                + "Для шага «Тип покрытия козырька» (группа «Козырёк») варианты: Металлочерепица; Профнастил.");
    }

    @Test
    void optionsQuestionAboutUnknownStepAsksToNameItMoreExactly() {
        modelNamesStep("цвет стен");

        assertThat(optionsReply("Какие бывают цвета стен?")).isEqualTo("Не нашёл шаг «цвет стен». Назовите, пожалуйста, шаг точнее.");
    }

    @Test
    void optionsQuestionWithoutAnyStepAsksWhichStep() {
        llm.on("extract_asked_step", Map.of());

        assertThat(optionsReply("Какие есть варианты?")).isEqualTo("Назовите шаг, про который спрашиваете, — подскажу варианты ответа.");
    }

    @Test
    void optionsQuestionBeforeInspectionIsChosenAsksToChooseIt() {
        SessionStateView noCatalog = new SessionStateView("select_inspection", ru.sbrf.cpri.agent.enums.StageState.ACTIVE, Map.of(), null);

        OkStepOutcome ok = (OkStepOutcome) stepOptions.execute(ctx("Какие есть варианты?", noCatalog));

        assertThat(ok.getData().get("reply")).isEqualTo("Сначала назовите обследование, которое хотите заполнять.");
        assertThat(llm.calls()).isEmpty();
    }

    @Test
    void finishInspectionCountsDistinctStepsSavedInTheSession() {
        Map<String, Map<String, Object>> data = new LinkedHashMap<>();
        data.put("select_inspection", ru.sbrf.cpri.agent.support.InspectionFixtures.selectData(ru.sbrf.cpri.agent.support.InspectionFixtures.catalog()));
        data.put("fill", ru.sbrf.cpri.agent.support.InspectionFixtures.fillData(Map.of(), emptyBatch, List.of(), Map.of("st-1", "40", "st-2", "Плитка")));
        SessionStateView state = new SessionStateView("fill", ru.sbrf.cpri.agent.enums.StageState.EXECUTING, data, null);

        OkStepOutcome ok = (OkStepOutcome) new FinishInspectionStep(texts).execute(ctx("завершить", state));

        assertThat(ok.getData().get("reply")).isEqualTo("Спасибо! За эту сессию сохранил 2 ответа для обследования «Крыльцо». Обследование завершено.");
    }
}
