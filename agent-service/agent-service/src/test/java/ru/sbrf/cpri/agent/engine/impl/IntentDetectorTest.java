package ru.sbrf.cpri.agent.engine.impl;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.domain.model.PendingQuestion;
import ru.sbrf.cpri.agent.engine.impl.IntentDetectorImpl;
import ru.sbrf.cpri.agent.enums.Intent;
import ru.sbrf.cpri.agent.enums.StageState;
import ru.sbrf.cpri.agent.support.DemoTaskConfig;
import ru.sbrf.cpri.agent.support.FakeLlm;
import ru.sbrf.cpri.agent.task.TaskRegistry;
import ru.sbrf.cpri.agent.task.spi.OkStepOutcome;
import ru.sbrf.cpri.agent.task.spi.SessionStateView;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepResults;
import ru.sbrf.cpri.agent.task.spi.TaskDefinition;

class IntentDetectorTest {

    private final TaskDefinition demo = new DemoTaskConfig().demoTask();
    private final FakeLlm llm = new FakeLlm();
    private final IntentDetectorImpl detector = new IntentDetectorImpl(new TaskRegistry(List.of(demo)), llm);

    private StepContext ctx(StageState state, PendingQuestion pending, String text) {
        return new StepContext(UUID.randomUUID(), UUID.randomUUID(), "u", "DEMO", "collect", state, 0, -1, 1, "k", text,
                new SessionStateView("collect", state, Map.of(), pending), StepResults.empty(), null);
    }

    @Test
    void allowedIntentsDependOnTaskAndStageState() {
        assertThat(detector.allowed(demo, StageState.ACTIVE)).containsExactly(Intent.DIALOG, Intent.QUESTION, Intent.FINISH_STAGE, Intent.FINISH_TASK);
        assertThat(detector.allowed(demo, StageState.AWAITING_CONFIRMATION)).contains(Intent.CONFIRM, Intent.DECLINE);
    }

    @Test
    void modelChoiceIsParsedAndQuestionNameIsKept() {
        llm.on("detect_intent", Map.of("intent", "question", "question", "what_value"));

        OkStepOutcome ok = (OkStepOutcome) detector.execute(ctx(StageState.ACTIVE, null, "что ввёл?"));

        assertThat(ok.getData()).containsEntry("intent", "QUESTION").containsEntry("question", "what_value");
    }

    @Test
    void confirmIsNotOfferedWhenNothingWaitsForConfirmation() {
        llm.on("detect_intent", Map.of("intent", "confirm"));

        OkStepOutcome ok = (OkStepOutcome) detector.execute(ctx(StageState.ACTIVE, null, "да"));

        assertThat(ok.getData()).containsEntry("intent", "DIALOG");
    }

    @Test
    void promptMentionsPendingQuestionAndConfirmationState() {
        llm.on("detect_intent", Map.of("intent", "dialog"));
        PendingQuestion pending = new PendingQuestion("CHOOSE_STEP", "Какой шаг?", List.of(), 0, 0, Map.of());

        detector.execute(ctx(StageState.AWAITING_CONFIRMATION, pending, "ответ"));

        String prompt = llm.calls().get(0).getSystemPrompt();
        assertThat(prompt).contains("Агент ждёт ответа на свой вопрос: «Какой шаг?»").contains("ждёт подтверждения")
                .contains("- confirm —").contains("- decline —").contains("what_value: какое значение введено");
    }

    @Test
    void modelSilenceMeansDialog() {
        OkStepOutcome ok = (OkStepOutcome) detector.execute(ctx(StageState.ACTIVE, null, "что-то"));

        assertThat(ok.getData()).containsEntry("intent", "DIALOG");
    }
}
