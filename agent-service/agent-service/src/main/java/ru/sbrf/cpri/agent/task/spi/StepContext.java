package ru.sbrf.cpri.agent.task.spi;

import java.util.Map;
import java.util.UUID;
import lombok.Value;
import ru.sbrf.cpri.agent.enums.StageState;

/**
 * Всё, что нужно функции шага: идентификаторы, номер попытки, ключ идемпотентности, текст пользователя, состояние,
 * результаты предыдущих шагов сообщения и данные элемента цикла. Клиенты основных сервисов в контекст не входят: функция
 * шага получает их через конструктор как обычный бин.
 */
@Value
public class StepContext {

    UUID sessionId;
    UUID messageId;
    String userId;
    String taskId;
    String stageId;
    StageState stageState;
    int stepIndex;
    int itemIndex;
    int attempt;
    String idempotencyKey;
    String text;
    SessionStateView state;
    StepResults results;
    Map<String, Object> item;

    public StepContext(UUID sessionId, UUID messageId, String userId, String taskId, String stageId, StageState stageState, int stepIndex, int itemIndex, int attempt, String idempotencyKey, String text, SessionStateView state, StepResults results, Map<String, Object> item) {
        this.sessionId = sessionId;
        this.messageId = messageId;
        this.userId = userId;
        this.taskId = taskId;
        this.stageId = stageId;
        this.stageState = stageState;
        this.stepIndex = stepIndex;
        this.itemIndex = itemIndex;
        this.attempt = attempt;
        this.idempotencyKey = idempotencyKey;
        this.text = text;
        this.state = state;
        this.results = results;
        this.item = item == null ? Map.of() : item;
    }

    public boolean inLoop() {
        return itemIndex >= 0;
    }
}
