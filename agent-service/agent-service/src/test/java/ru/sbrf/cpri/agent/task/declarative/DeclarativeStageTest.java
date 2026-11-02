package ru.sbrf.cpri.agent.task.declarative;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.domain.model.OptionView;
import ru.sbrf.cpri.agent.domain.model.PendingQuestion;
import ru.sbrf.cpri.agent.enums.Scope;
import ru.sbrf.cpri.agent.enums.StageState;
import ru.sbrf.cpri.agent.support.FakeLlm;
import ru.sbrf.cpri.agent.task.spi.ActionDefinition;
import ru.sbrf.cpri.agent.task.spi.ActionRequest;
import ru.sbrf.cpri.agent.task.spi.AllowedExitDecision;
import ru.sbrf.cpri.agent.task.spi.AskConfirmationTransition;
import ru.sbrf.cpri.agent.task.spi.BlockedExitDecision;
import ru.sbrf.cpri.agent.task.spi.CompleteTransition;
import ru.sbrf.cpri.agent.task.spi.FieldDefinition;
import ru.sbrf.cpri.agent.task.spi.QuestionSpec;
import ru.sbrf.cpri.agent.task.spi.SessionStateView;
import ru.sbrf.cpri.agent.task.spi.StageDefinition;
import ru.sbrf.cpri.agent.task.spi.StageSpec;
import ru.sbrf.cpri.agent.task.spi.StayTransition;
import ru.sbrf.cpri.agent.task.spi.TaskDefinition;
import ru.sbrf.cpri.agent.task.spi.TaskSpec;

/** Решения типового этапа по состоянию: переход, выход по просьбе, цепочки шагов. Без базы и очереди. */
class DeclarativeStageTest {

    private static final Map<String, Object> HOUSE = Map.of("id", "h12", "label", "Ленина, 12");

    private final DeclarativeTaskFactory factory = new DeclarativeTaskFactory(new FakeLlm(), new DeclarativeTexts());

    private TaskDefinition task(boolean confirm, ActionDefinition action) {
        StageSpec first = StageSpec.builder().id("first").title("Первый").field(FieldDefinition.required("house", "дом"))
                .field(FieldDefinition.optional("note", "заметка")).requiresConfirmation(confirm).action(action).build();
        StageSpec second = StageSpec.builder().id("second").title("Второй").field(FieldDefinition.required("phone", "телефон")).build();
        return factory.create(TaskSpec.builder().id("T").title("Задача").description("d").serviceId("svc").stage(first).stage(second).build());
    }

    private static SessionStateView state(Map<String, Map<String, Object>> data, PendingQuestion pending) {
        return new SessionStateView("first", StageState.ACTIVE, data, pending);
    }

    @Test
    void stageStaysWhileRequiredFieldsAreMissing() {
        StageDefinition stage = task(false, null).stages().get(0);

        assertThat(stage.nextTransition(state(Map.of(), null))).isInstanceOf(StayTransition.class);
        assertThat(stage.nextTransition(state(Map.of("first", Map.of("note", Map.of("id", "x", "label", "x"))), null))).isInstanceOf(StayTransition.class);
    }

    @Test
    void filledStageCompletesByItselfOrAsksForConfirmation() {
        Map<String, Map<String, Object>> filled = Map.of("first", Map.of("house", HOUSE));

        assertThat(task(false, null).stages().get(0).nextTransition(state(filled, null))).isInstanceOf(CompleteTransition.class);
        assertThat(task(true, null).stages().get(0).nextTransition(state(filled, null))).isInstanceOf(AskConfirmationTransition.class)
                .extracting(t -> ((AskConfirmationTransition) t).getText()).asString().contains("дом — Ленина, 12");
    }

    @Test
    void exitIsBlockedUntilFieldsAreFilledAndWhileAnswerIsAwaited() {
        StageDefinition stage = task(false, null).stages().get(0);
        PendingQuestion pending = new PendingQuestion("CHOOSE_OPTION", "?", List.of(new OptionView("a", "A")), 0, 0, Map.of());

        assertThat(stage.exitCheck(state(Map.of(), null), Scope.STAGE)).isInstanceOf(BlockedExitDecision.class)
                .extracting(d -> ((BlockedExitDecision) d).getHint()).isEqualTo("Сначала нужно указать: дом.");
        assertThat(stage.exitCheck(state(Map.of("first", Map.of("house", HOUSE)), pending), Scope.STAGE)).isInstanceOf(BlockedExitDecision.class)
                .extracting(d -> ((BlockedExitDecision) d).getHint()).isEqualTo("Сначала ответьте на вопрос или напишите «пропустить».");
    }

    @Test
    void wholeTaskCanBeFinishedOnlyFromTheLastStage() {
        TaskDefinition task = task(false, null);
        SessionStateView filled = state(Map.of("first", Map.of("house", HOUSE), "second", Map.of("phone", Map.of("id", "1", "label", "1"))), null);

        assertThat(task.stages().get(0).exitCheck(filled, Scope.STAGE)).isInstanceOf(AllowedExitDecision.class);
        assertThat(task.stages().get(0).exitCheck(filled, Scope.TASK)).isInstanceOf(BlockedExitDecision.class)
                .extracting(d -> ((BlockedExitDecision) d).getHint()).asString().contains("последнем этапе").contains("«Первый»");
        assertThat(task.stages().get(1).exitCheck(filled, Scope.TASK)).isInstanceOf(AllowedExitDecision.class);
    }

    @Test
    void executionChainHasRequestsResultAndTheNextStageMessageWhereNeeded() {
        ActionRequest a = new ActionRequest("a", ctx -> Map.of());
        ActionRequest b = new ActionRequest("b", ctx -> Map.of());
        TaskDefinition task = task(true, ActionDefinition.of("{a.id}", a, b));

        assertThat(task.stages().get(0).executionChain(Scope.STAGE).getSteps()).containsExactly("first.a", "first.b", "compose_result", "enter_next_stage");
        assertThat(task.stages().get(0).executionChain(Scope.TASK).getSteps()).containsExactly("first.a", "first.b", "compose_result");
        assertThat(task(false, null).stages().get(0).executionChain(Scope.STAGE).getSteps()).containsExactly("enter_next_stage");
        assertThat(task(false, null).stages().get(1).executionChain(Scope.STAGE).getSteps()).isEmpty();
        assertThat(task(false, ActionDefinition.of(null, a)).stages().get(0).executionChain(Scope.TASK).getSteps()).containsExactly("first.a");
    }

    @Test
    void stageTextsAndDescriptionHaveDefaults() {
        StageDefinition stage = task(false, null).stages().get(1);

        assertThat(stage.dialogDescription()).isEqualTo("пользователь называет данные этапа «Второй»");
        assertThat(stage.completionText(state(Map.of(), null), Scope.STAGE)).isEqualTo("Этап «Второй» завершён.");
        assertThat(stage.declinedText(state(Map.of(), null))).isEqualTo("Хорошо, продолжаем. Что поправить?");
        assertThat(stage.itemChains().forKind("field").getSteps()).containsExactly("resolve_field");
        assertThat(stage.itemChains().forKind("other").getSteps()).isEmpty();
    }

    @Test
    void taskTakesItsIdentityFromTheSpecAndOffersTheStageExitOnlyWithSeveralStages() {
        TaskDefinition two = task(false, null);
        TaskDefinition one = factory.create(TaskSpec.builder().id("ONE").title("Одна").description("d").serviceId("svc")
                .stage(StageSpec.builder().id("only").title("Единственный").build())
                .question(QuestionSpec.builder().name("q").description("вопрос").build()).build());

        assertThat(two.id()).isEqualTo("T");
        assertThat(two.title()).isEqualTo("Задача");
        assertThat(two.serviceId()).isEqualTo("svc");
        assertThat(two.finishIntents()).isEqualTo(Set.of(Scope.STAGE, Scope.TASK));
        assertThat(one.finishIntents()).isEqualTo(Set.of(Scope.TASK));
        assertThat(one.questions()).hasSize(1);
        assertThat(one.questions().get(0).getSteps().getSteps()).containsExactly("compose_answer");
        assertThat(one.clarification()).isNotNull();
        assertThat(two.steps().stream().map(s -> s.name()).toList()).doesNotHaveDuplicates();
    }
}
