package ru.sbrf.cpri.agent;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import ru.sbrf.cpri.agent.domain.dto.MessageDto;
import ru.sbrf.cpri.agent.domain.dto.SessionDto;
import ru.sbrf.cpri.agent.engine.MessageProcessor;
import ru.sbrf.cpri.agent.engine.StaleMessageSweeper;
import ru.sbrf.cpri.agent.engine.StepResultCodec;
import ru.sbrf.cpri.agent.engine.TaskStateManager;
import ru.sbrf.cpri.agent.enums.MessageRole;
import ru.sbrf.cpri.agent.enums.MessageStatus;
import ru.sbrf.cpri.agent.enums.StageState;
import ru.sbrf.cpri.agent.exceptions.ModelUnavailableException;
import ru.sbrf.cpri.agent.kafka.dto.StepCommandEvent;
import ru.sbrf.cpri.agent.service.dao.MessageDaoService;
import ru.sbrf.cpri.agent.service.dao.SessionDaoService;
import ru.sbrf.cpri.agent.service.dao.StepResultDaoService;
import ru.sbrf.cpri.agent.support.AbstractAgentTest;
import ru.sbrf.cpri.agent.support.DemoTaskConfig;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/** Повторы, FAILED, повторная доставка команды и зависшие сообщения. */
@Import(DemoTaskConfig.class)
class ReliabilityTest extends AbstractAgentTest {

    @Autowired
    SessionDaoService sessions;
    @Autowired
    MessageDaoService messages;
    @Autowired
    StepResultDaoService results;
    @Autowired
    TaskStateManager states;
    @Autowired
    StepResultCodec codec;
    @Autowired
    MessageProcessor processor;
    @Autowired
    StaleMessageSweeper sweeper;

    private void dictate(String stepAlias) {
        modelStructures(part("толщина 40", "толщина основания", "40"));
        modelMatchesSteps(stepAlias);
    }

    @Test
    void technicalFailureIsRetriedWithDelayAndThenSucceeds() throws Exception {
        Chat chat = startFilling();
        dictate("S1");
        inspections.failNextPuts(2);

        chat.say("толщина основания 40");

        assertThat(chat.last.get("status").asText()).isEqualTo("DONE");
        assertThat(inspections.answers()).containsEntry("st-1", "40");
        JsonNode write = stepNamed(chat.last, "write");
        assertThat(write.get("attempt").asInt()).as("записано с третьей попытки").isEqualTo(3);
        assertThat(inspections.putLog()).hasSize(1);
    }

    @Test
    void messageFailsAfterAllRetriesAndTheSessionIsReleased() throws Exception {
        Chat chat = startFilling();
        dictate("S1");
        inspections.failNextPuts(100);

        chat.say("толщина основания 40");

        assertThat(chat.last.get("status").asText()).isEqualTo("FAILED");
        assertThat(chat.last.at("/error/code").asText()).isEqualTo("STEP_FAILED");
        assertThat(chat.last.at("/error/message").asText()).as("пользователю — фиксированный текст без внутренних деталей")
                .isEqualTo("Не удалось выполнить действие. Повторите, пожалуйста, сообщение позже.").doesNotContain("inspections-service");
        assertThat(chat.sessionRow().get("busy").asBoolean()).isFalse();
        // Сессия свободна: после восстановления сервиса то же сообщение обрабатывается.
        inspections.failNextPuts(0);
        chat.say("толщина основания 40");
        assertThat(chat.last.get("status").asText()).isEqualTo("DONE");
        assertThat(inspections.answers()).containsEntry("st-1", "40");
    }

    @Test
    void modelOutageDuringProcessingFailsMessageWithModelUnavailableCode() throws Exception {
        Chat chat = startFilling();
        llm.failWith(new ModelUnavailableException("GigaChat недоступен"));

        chat.say("что-нибудь");

        assertThat(chat.last.get("status").asText()).isEqualTo("FAILED");
        assertThat(chat.last.at("/error/code").asText()).isEqualTo("MODEL_UNAVAILABLE");
        assertThat(chat.last.at("/error/message").asText()).startsWith("Модель сейчас недоступна");
        assertThat(chat.sessionRow().get("busy").asBoolean()).isFalse();
        assertThat(llm.count("structure_message")).as("попытки: ни одной модели не вызвано, кроме detect_intent").isZero();
    }

    @Test
    void redeliveredCommandOfFinishedStepJustMovesTheMessageOn() throws Exception {
        llm.on("select_task", Map.of("task", "DEMO"));
        SessionDto session = sessions.save(SessionDto.builder().userId(USER).taskId("DEMO").stage("collect").stageState(StageState.ACTIVE).build());
        states.create(session.getId());
        MessageDto message = messages.save(MessageDto.builder().sessionId(session.getId()).role(MessageRole.USER).text("значение")
                .status(MessageStatus.QUEUED).build());
        assertThat(sessions.tryAcquireLock(session.getId(), message.getId())).isTrue();
        // Шаг 0 выполнен и записан, но следующая команда потерялась; брокер доставляет команду шага 0 повторно.
        StepCommandEvent first = new StepCommandEvent(message.getId(), session.getId(), 0, -1, "detect_intent", 1);
        results.save(codec.encode(first, StepOutcome.ok(Map.of("intent", "DIALOG")), Instant.now()));

        processor.onCommand(first);
        processor.onCommand(first);

        JsonNode status = awaitStatus(session.getId(), message.getId());
        assertThat(status.get("status").asText()).isEqualTo("DONE");
        assertThat(status.at("/result/reply").asText()).isEqualTo("Принято: значение");
        assertThat(results.findByMessage(message.getId())).extracting("stepName").containsExactly("detect_intent", "collect_value");
        assertThat(sessions.findById(session.getId()).orElseThrow().getActiveMessageId()).isNull();
    }

    @Test
    void commandOfFinishedMessageIsIgnored() throws Exception {
        Chat chat = startFilling();
        UUID messageId = UUID.fromString(chat.last.get("messageId").asText());
        long before = results.findByMessage(messageId).size();

        processor.onCommand(new StepCommandEvent(messageId, chat.sessionId, 0, -1, "detect_intent", 1));

        assertThat(results.findByMessage(messageId)).hasSize((int) before);
    }

    @Test
    void sweeperFailsMessageThatNeverMovedAndReleasesTheLock() {
        SessionDto session = sessions.save(SessionDto.builder().userId(USER).taskId("DEMO").stage("collect").stageState(StageState.ACTIVE).build());
        MessageDto message = messages.save(MessageDto.builder().sessionId(session.getId()).role(MessageRole.USER).text("потерялась")
                .status(MessageStatus.QUEUED).build());
        sessions.tryAcquireLock(session.getId(), message.getId());

        assertThat(sweeper.sweep(Instant.now().minusSeconds(60))).as("свежие сообщения не трогаем").isZero();
        assertThat(sweeper.sweep(Instant.now().plusSeconds(60))).isEqualTo(1);

        MessageDto failed = messages.findById(message.getId()).orElseThrow();
        assertThat(failed.getStatus()).isEqualTo(MessageStatus.FAILED);
        assertThat(failed.getErrorCode().name()).isEqualTo("STUCK");
        assertThat(sessions.findById(session.getId()).orElseThrow().getActiveMessageId()).isNull();
    }

    private JsonNode awaitStatus(UUID sessionId, UUID messageId) {
        return new Chat(sessionId).waitDone(messageId);
    }

    private static JsonNode stepNamed(JsonNode status, String name) {
        for (JsonNode step : status.get("steps")) {
            if (step.get("name").asText().equals(name)) {
                return step;
            }
        }
        throw new AssertionError("нет шага " + name + " в " + status.get("steps"));
    }
}
