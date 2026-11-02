package ru.sbrf.cpri.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import ru.sbrf.cpri.agent.support.AbstractAgentTest;
import ru.sbrf.cpri.agent.support.DemoTaskConfig;

/** Общие механизмы движка на тестовой задаче DEMO: подтверждение, автозавершение, выход, вопросы, переход между этапами. */
@Import(DemoTaskConfig.class)
class GenericEngineFlowTest extends AbstractAgentTest {

    @BeforeEach
    void chooseDemoTask() {
        llm.on("select_task", Map.of("task", "DEMO"));
    }

    @Test
    void completeTransitionRunsExecutionStepsWithoutAskingAndAdvancesToNextStage() throws Exception {
        Chat chat = startChat("auto");

        assertThat(chat.reply()).isEqualTo("Применено: auto");
        assertThat(chat.stepNames()).containsExactly("detect_intent", "collect_value", "apply");
        assertThat(chat.stage()).isEqualTo("ACTIVE");
        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("done");
    }

    @Test
    void askConfirmationWaitsAndYesRunsExecutionStepsAndAdvances() throws Exception {
        Chat chat = startChat("ask1");
        assertThat(chat.stage()).isEqualTo("AWAITING_CONFIRMATION");
        assertThat(chat.reply()).isEqualTo("Принято: ask1\nПодтвердите?");
        assertThat(chat.last.at("/result/pendingQuestion").asText()).isEqualTo("Подтвердите?");
        llm.on("detect_intent", Map.of("intent", "confirm"));

        chat.say("да");

        assertThat(chat.reply()).isEqualTo("Применено: ask1");
        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("done");
        assertThat(chat.sessionRow().get("stageState").asText()).isEqualTo("ACTIVE");
    }

    @Test
    void payloadOfTheDialogStepsComesBackInTheResultOfTheMessageThatAsksForConfirmation() throws Exception {
        Chat chat = startChat("askpay");

        assertThat(chat.stage()).isEqualTo("AWAITING_CONFIRMATION");
        assertThat(chat.last.at("/result/payload/collected").asText()).isEqualTo("askpay");
    }

    @Test
    void payloadOfTheExecutionStepsComesBackWhenTheStageIsCompletedAndBelongsOnlyToThatMessage() throws Exception {
        Chat chat = startChat("askpay");
        llm.on("detect_intent", Map.of("intent", "confirm"));

        chat.say("да");

        assertThat(chat.reply()).isEqualTo("Применено: askpay");
        assertThat(chat.last.at("/result/payload/applied").asText()).isEqualTo("askpay");
        assertThat(chat.last.at("/result/payload/collected").isMissingNode()).isTrue();
    }

    @Test
    void branchOfANegativeOutcomeCanAddItsOwnPayloadToTheReply() throws Exception {
        Chat chat = startChat("badpay");

        assertThat(chat.reply()).isEqualTo("Плохое значение");
        assertThat(chat.last.at("/result/payload/rejected").asText()).isEqualTo("badpay");
    }

    @Test
    void resultHasNoPayloadFieldWhenNeitherAStepNorABranchAddedOne() throws Exception {
        Chat chat = startChat("auto");

        assertThat(chat.last.at("/result").isMissingNode()).isFalse();
        assertThat(chat.last.at("/result/payload").isMissingNode()).isTrue();
    }

    @Test
    void newDataWhileAwaitingConfirmationDropsTheConfirmation() throws Exception {
        Chat chat = startChat("ask1");
        assertThat(chat.stage()).isEqualTo("AWAITING_CONFIRMATION");

        chat.say("другое значение");

        assertThat(chat.stage()).isEqualTo("ACTIVE");
        assertThat(chat.reply()).isEqualTo("Принято: другое значение");
    }

    @Test
    void questionOnlyReadsAndKeepsAwaitingConfirmation() throws Exception {
        Chat chat = startChat("ask1");
        llm.on("detect_intent", Map.of("intent", "question", "question", "what_value"));

        chat.say("что я ввёл?");

        assertThat(chat.reply()).isEqualTo("Значение: ask1");
        assertThat(chat.stage()).isEqualTo("AWAITING_CONFIRMATION");
        assertThat(chat.stepNames()).containsExactly("detect_intent", "answer_value");
        chat.say("а теперь?");
        assertThat(chat.reply()).isEqualTo("Значение: ask1");
    }

    @Test
    void exitIsBlockedWithHintUntilThereIsWhatToFinish() throws Exception {
        llm.on("select_task", Map.of("task", "DEMO"));
        llm.on("detect_intent", Map.of("intent", "finish_stage"));
        Chat chat = startChat("bad");
        assertThat(chat.reply()).isEqualTo("Сначала введите значение");
        assertThat(chat.stepNames()).containsExactly("detect_intent");
        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("collect");
    }

    @Test
    void finishStageIsAllowedWhenValueExistsAndAdvances() throws Exception {
        Chat chat = startChat("значение");
        assertThat(chat.reply()).isEqualTo("Принято: значение");
        llm.on("detect_intent", Map.of("intent", "finish_stage"));

        chat.say("завершить этап");

        assertThat(chat.reply()).isEqualTo("Применено: значение");
        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("done");
        assertThat(chat.last.at("/result/finished").asBoolean()).isFalse();
    }

    @Test
    void finishTaskCompletesTheWholeTaskAtOnce() throws Exception {
        Chat chat = startChat("значение");
        llm.on("detect_intent", Map.of("intent", "finish_task"));

        chat.say("завершить задачу");

        assertThat(chat.last.at("/result/finished").asBoolean()).isTrue();
        assertThat(chat.sessionRow().get("stageState").asText()).isEqualTo("FINISHED");
        assertThat(chat.sendStatus("ещё")).isEqualTo(410);
    }

    @Test
    void lastStageFinishesTheTaskWhenStageIsCompleted() throws Exception {
        Chat chat = startChat("auto");
        llm.on("detect_intent", Map.of("intent", "finish_stage"));

        chat.say("завершить этап");

        assertThat(chat.last.at("/result/finished").asBoolean()).isTrue();
        assertThat(chat.reply()).isEqualTo("Задача завершена");
    }

    @Test
    void negativeOutcomeInMainChainRepliesWithBranchTextAndSkipsTransition() throws Exception {
        Chat chat = startChat("bad value");

        assertThat(chat.reply()).isEqualTo("Плохое значение");
        assertThat(chat.last.get("status").asText()).isEqualTo("DONE");
        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("collect");
    }

    @Test
    void unknownIntentFromModelFallsBackToDialog() throws Exception {
        Chat chat = startChat("значение");
        llm.on("detect_intent", Map.of("intent", "что-то странное"));

        chat.say("ещё значение");

        assertThat(chat.reply()).isEqualTo("Принято: ещё значение");
    }
}
