package ru.sbrf.cpri.agent.task.inspection;

import static org.assertj.core.api.Assertions.assertThat;
import static ru.sbrf.cpri.agent.support.InspectionFixtures.ctx;
import static ru.sbrf.cpri.agent.support.InspectionFixtures.resultsOf;
import static ru.sbrf.cpri.agent.support.InspectionFixtures.view;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.task.inspection.llm.ReplyInterpreter;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionBatch;
import ru.sbrf.cpri.agent.domain.model.PendingQuestion;
import ru.sbrf.cpri.agent.enums.ClarificationAction;
import ru.sbrf.cpri.agent.support.FakeLlm;
import ru.sbrf.cpri.agent.support.InspectionFixtures;
import ru.sbrf.cpri.agent.task.spi.AllowedExitDecision;
import ru.sbrf.cpri.agent.task.spi.AskConfirmationTransition;
import ru.sbrf.cpri.agent.task.spi.BranchContext;
import ru.sbrf.cpri.agent.task.spi.BranchResult;
import ru.sbrf.cpri.agent.task.spi.ClarificationResult;
import ru.sbrf.cpri.agent.task.spi.ClarifyBranchResult;
import ru.sbrf.cpri.agent.task.spi.CompleteTransition;
import ru.sbrf.cpri.agent.task.spi.ReplyBranchResult;
import ru.sbrf.cpri.agent.task.spi.StayTransition;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepResults;

/** Ветви негативных исходов и разбор ответа на уточнение. */
@SuppressWarnings("unchecked")
class InspectionClarificationTest {

    private final FakeLlm llm = new FakeLlm();
    private final InspectionTexts texts = new InspectionTexts();
    private final FillBranches branches = new FillBranches(texts);
    private final InspectionClarificationHandler handler = new InspectionClarificationHandler(new ReplyInterpreter(llm), texts);

    private static Map<String, Object> payload(String step, String value, String stepId) {
        return new ru.sbrf.cpri.agent.task.inspection.model.Part(step + " " + value, step, null, value, false, stepId, 0).toPayload();
    }

    private StepContext partCtx(Map<String, String> filled, StepResults results, String step, String value, String stepId) {
        return ctx("текст", view(filled), payload(step, value, stepId), 0, results);
    }

    private BranchContext negative(StepContext ctx, String kind, Map<String, Object> payload, int attempts) {
        return new BranchContext(ctx, "resolve_step", kind, payload, 0, attempts);
    }

    // ------------------------------------------------------------------ ветви

    @Test
    void stepNotFoundBecomesChooseStepClarificationWithoutOptions() {
        ClarifyBranchResult clarify = (ClarifyBranchResult) branches.handle(negative(partCtx(Map.of(), StepResults.empty(), "цвет стен", "синий", null),
                InspectionSteps.STEP_NOT_FOUND, Map.of(), 0));

        assertThat(clarify.getKind()).isEqualTo(ClarificationKinds.CHOOSE_STEP);
        assertThat(clarify.getText()).isEqualTo("Не нашёл шаг «цвет стен». Назовите, пожалуйста, шаг точнее.");
        assertThat(clarify.getOptions()).isEmpty();
        assertThat(clarify.getContext()).containsEntry("mention", "цвет стен").containsEntry("value", "синий");
    }

    @Test
    void ambiguousStepsAreOfferedAsOptionsWithCurrentValues() {
        ClarifyBranchResult clarify = (ClarifyBranchResult) branches.handle(negative(partCtx(Map.of("st-2", "Бетон"), StepResults.empty(), "покрытие", "плитка", null),
                InspectionSteps.STEP_AMBIGUOUS, Map.of("candidates", List.of("st-2", "st-4")), 0));

        assertThat(clarify.getText()).contains("Похожие шаги:").contains("— «Тип покрытия» (группа «Крыльцо») — сейчас: «Бетон»");
        assertThat(clarify.getOptions()).extracting("id").containsExactly("st-2", "st-4");
        assertThat(clarify.getContext().get("candidateIds")).isEqualTo(List.of("st-2", "st-4"));
    }

    @Test
    void unfitValueAsksByStepTypeAndListsOptionsOfSelectStep() {
        ClarifyBranchResult select = (ClarifyBranchResult) branches.handle(negative(partCtx(Map.of(), StepResults.empty(), "покрытие", "паркет", null),
                InspectionSteps.VALUE_UNFIT, Map.of("stepId", "st-2"), 0));
        ClarifyBranchResult number = (ClarifyBranchResult) branches.handle(negative(partCtx(Map.of(), StepResults.empty(), "толщина", "много", null),
                InspectionSteps.VALUE_UNFIT, Map.of("stepId", "st-1"), 0));
        ClarifyBranchResult text = (ClarifyBranchResult) branches.handle(negative(partCtx(Map.of(), StepResults.empty(), "комментарий", "x", null),
                InspectionSteps.VALUE_UNFIT, Map.of("stepId", "st-3"), 0));

        assertThat(select.getKind()).isEqualTo(ClarificationKinds.ASK_OPTION);
        assertThat(select.getOptions()).extracting("label").containsExactly("Плитка", "Бетон");
        assertThat(number.getKind()).isEqualTo(ClarificationKinds.ASK_NUMBER);
        assertThat(text.getKind()).isEqualTo(ClarificationKinds.ASK_TEXT);
    }

    @Test
    void clarificationAfterTwoAttemptsOffersToSkipAndStartsWithWhatThisMessageSaved() {
        StepResults saved = resultsOf("write", 0, Map.of("written", true, "stepId", "st-3", "value", "ок"),
                "write", 1, Map.of("written", false));

        ClarifyBranchResult clarify = (ClarifyBranchResult) branches.handle(negative(partCtx(Map.of("st-3", "ок"), saved, "цвет стен", "синий", null),
                InspectionSteps.STEP_NOT_FOUND, Map.of(), 2));

        assertThat(clarify.getText()).startsWith("Записал:\n— Комментарий: ок\nНе нашёл шаг «цвет стен»").endsWith("этот пункт можно пропустить.");
    }

    @Test
    void nothingRecognizedIsAPlainReply() {
        BranchResult result = branches.handle(new BranchContext(ctx("привет", view(Map.of())), "structure_split", InspectionSteps.NOTHING_RECOGNIZED,
                Map.of(), -1, 0));

        assertThat(((ReplyBranchResult) result).getText()).startsWith("Не нашёл в сообщении шагов и значений");
    }

    @Test
    void selectBranchesAnswerWithListOrEmptyMessage() {
        SelectBranches select = new SelectBranches(texts);
        ReplyBranchResult notFound = (ReplyBranchResult) select.handle(new BranchContext(ctx("x", view(Map.of())), "select_inspection",
                InspectionSteps.INSPECTION_NOT_FOUND, Map.of("names", List.of("А", "Б")), -1, 0));
        ReplyBranchResult none = (ReplyBranchResult) select.handle(new BranchContext(ctx("x", view(Map.of())), "select_inspection",
                InspectionSteps.NO_INSPECTIONS, Map.of(), -1, 0));

        assertThat(notFound.getText()).isEqualTo("Не понял, какое обследование вы имеете в виду. Доступные: А, Б.");
        assertThat(notFound.getOptions()).extracting("label").containsExactly("А", "Б");
        assertThat(none.getText()).isEqualTo("Пока нет ни одного доступного обследования.");
    }

    // ------------------------------------------------------------------ разбор ответа

    private PendingQuestion pending(String kind, String stepId, List<String> candidates) {
        Map<String, Object> context = new java.util.LinkedHashMap<>();
        context.put("fragment", "покрытие паркет");
        context.put("mention", "покрытие");
        context.put("value", "паркет");
        if (stepId != null) {
            context.put("stepId", stepId);
        }
        context.put("candidateIds", candidates);
        return new PendingQuestion(kind, "Вопрос?", List.of(), 0, 1, context);
    }

    private ClarificationResult resolve(PendingQuestion question, String reply) {
        return handler.resolve(ctx(reply, InspectionFixtures.view(Map.of())), question, reply);
    }

    @Test
    void skipRecordsTheFragmentInTheBatchAndDropsTheItem() {
        llm.on("interpret_reply", Map.of("action", "skip"));

        ClarificationResult result = resolve(pending(ClarificationKinds.ASK_OPTION, "st-2", List.of()), "пропусти");

        assertThat(result.getAction()).isEqualTo(ClarificationAction.SKIP);
        assertThat((List<Object>) ((Map<String, Object>) result.getStatePatch().get("batch")).get("skipped")).containsExactly("покрытие паркет");
    }

    @Test
    void valueAnswerKeepsTheStepAndReplacesTheValue() {
        llm.on("interpret_reply", Map.of("action", "value", "value", "бетон"));

        ClarificationResult result = resolve(pending(ClarificationKinds.ASK_OPTION, "st-2", List.of()), "бетон");

        assertThat(result.getAction()).isEqualTo(ClarificationAction.ANSWER);
        assertThat(result.getItemPayloadPatch()).containsEntry("stepId", "st-2").containsEntry("value", "бетон");
    }

    @Test
    void chosenStepFromTheShownListIsAnAnswer() {
        llm.on("interpret_reply", Map.of("action", "choose", "step_id", "S2"));

        ClarificationResult result = resolve(pending(ClarificationKinds.CHOOSE_STEP, null, List.of("st-2", "st-4")), "второй");

        assertThat(result.getAction()).isEqualTo(ClarificationAction.ANSWER);
        assertThat(result.getItemPayloadPatch()).containsEntry("stepId", "st-4").doesNotContainKey("value");
    }

    @Test
    void stepNotFromTheNamedGroupIsDroppedAndGroupNarrowsTheOffer() {
        // Модель назвала группу «Козырёк» и подставила первый шаг списка — шаг не из этой группы не считается.
        llm.on("interpret_reply", Map.of("action", "choose", "step_id", "S1", "group", "Козырёк"));

        ClarificationResult result = resolve(pending(ClarificationKinds.CHOOSE_STEP, null, List.of("st-2", "st-4")), "в козырьке");

        assertThat(result.getAction()).isEqualTo(ClarificationAction.ANSWER);
        assertThat(result.getItemPayloadPatch()).containsEntry("stepId", "st-4");
    }

    @Test
    void groupWithSeveralStepsKeepsAskingButOnlyAboutThatGroup() {
        // Три шага «покрытие» в двух группах: названа группа с двумя из них — уточнение сужается.
        llm.on("interpret_reply", Map.of("action", "choose", "group", "Крыльцо"));

        ClarificationResult result = resolve(pending(ClarificationKinds.CHOOSE_STEP, null, List.of("st-1", "st-2", "st-4")), "на крыльце");

        assertThat(result.getAction()).isEqualTo(ClarificationAction.UNRECOGNIZED);
        assertThat(result.getContextPatch().get("candidateIds")).isEqualTo(List.of("st-1", "st-2"));
    }

    @Test
    void renameSearchesTheStepAgainFromScratch() {
        llm.on("interpret_reply", Map.of("action", "rename", "step", "комментарий", "value", "синий"));

        ClarificationResult result = resolve(pending(ClarificationKinds.CHOOSE_STEP, null, List.of()), "я имел в виду комментарий");

        assertThat(result.getAction()).isEqualTo(ClarificationAction.ANSWER);
        assertThat(result.getItemPayloadPatch()).containsEntry("stepMention", "комментарий").containsEntry("value", "синий")
                .containsEntry("stepId", null).containsEntry("groupMention", null);
    }

    @Test
    void renameWithoutNameAndUnclearAnswersKeepClarifying() {
        llm.on("interpret_reply", Map.of("action", "rename"));
        assertThat(resolve(pending(ClarificationKinds.CHOOSE_STEP, null, List.of()), "хм").getAction()).isEqualTo(ClarificationAction.UNRECOGNIZED);

        llm.on("interpret_reply", Map.of("action", "unclear"));
        assertThat(resolve(pending(ClarificationKinds.ASK_TEXT, "st-3", List.of()), "хм").getAction()).isEqualTo(ClarificationAction.UNRECOGNIZED);
    }

    @Test
    void reaskTextRebuildsTheQuestionWithTheNewAttemptNumber() {
        PendingQuestion question = pending(ClarificationKinds.ASK_OPTION, "st-2", List.of());

        String first = handler.reaskText(ctx("x", view(Map.of())), question, 1);
        String third = handler.reaskText(ctx("x", view(Map.of())), question, 2);

        assertThat(first).startsWith("Значение «паркет» не подходит для шага «Тип покрытия»").doesNotContain("можно пропустить");
        assertThat(third).endsWith("этот пункт можно пропустить.");
    }

    @Test
    void stagesDescribeFlowAndTransitions() {
        var select = new SelectInspectionStage(new SelectBranches(texts), texts);
        var fill = new FillInspectionStage(branches, texts);

        assertThat(select.id()).isEqualTo("select_inspection");
        assertThat(select.dialogChain().getSteps()).containsExactly("select_inspection");
        assertThat(select.executionChain(ru.sbrf.cpri.agent.enums.Scope.STAGE).getSteps()).containsExactly("load_catalog");
        assertThat(select.nextTransition(view(Map.of()))).isInstanceOf(ru.sbrf.cpri.agent.task.spi.CompleteTransition.class);
        assertThat(select.dialogDescription()).isNotBlank();

        assertThat(fill.id()).isEqualTo("fill");
        assertThat(fill.dialogChain().getSteps()).containsExactly("structure_split", "summarize");
        assertThat(fill.itemChains().forKind("part").getSteps()).containsExactly("resolve_step", "resolve_value", "write");
        assertThat(fill.itemChains().forKind("другое").getSteps()).isEmpty();
        assertThat(fill.executionChain(ru.sbrf.cpri.agent.enums.Scope.TASK).getSteps()).containsExactly("finish_inspection");
        assertThat(fill.nextTransition(view(Map.of()))).isInstanceOf(ru.sbrf.cpri.agent.task.spi.StayTransition.class);
        InspectionBatch completed = new InspectionBatch(Map.of(), List.of(), List.of(), List.of("Крыльцо"));
        assertThat(fill.nextTransition(view(Map.of(), completed, null))).isInstanceOf(ru.sbrf.cpri.agent.task.spi.AskConfirmationTransition.class);
        assertThat(fill.exitCheck(view(Map.of()), ru.sbrf.cpri.agent.enums.Scope.TASK)).isInstanceOf(ru.sbrf.cpri.agent.task.spi.AllowedExitDecision.class);
        assertThat(fill.declinedText(view(Map.of()))).startsWith("Хорошо, продолжаем");
    }

    @Test
    void inspectionTaskMetadata() {
        var task = new InspectionTask(new SelectInspectionStage(new SelectBranches(texts), texts), new FillInspectionStage(branches, texts), List.of(), handler);

        assertThat(task.id()).isEqualTo("FILL_INSPECTION");
        assertThat(task.stages()).hasSize(2);
        assertThat(task.finishIntents()).containsExactly(ru.sbrf.cpri.agent.enums.Scope.TASK);
        assertThat(task.clarification()).isSameAs(handler);
        assertThat(task.serviceId()).isEqualTo("inspections-service");
        assertThat(task.description()).contains("обследование");
        // Единственный вопрос задачи — варианты ответа у шага; прогресс вопросом не является: его фронт берёт из inspections-service.
        assertThat(task.questions()).singleElement().satisfies(question -> {
            assertThat(question.getName()).isEqualTo("options");
            assertThat(question.getSteps().getSteps()).containsExactly("step_options");
        });
    }
}
