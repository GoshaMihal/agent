package ru.sbrf.cpri.agent.kafka.dto;

import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/**
 * Команда «выполни шаг»: значение сообщения Kafka, ключ — sessionId (порядок шагов одной сессии). {@code itemIndex} равен -1
 * для шагов вне цикла, {@code stepIndex} для шагов цикла — номер шага в цепочке элемента.
 * Читается ObjectMapper'ом Spring Cloud Stream без модулей, поэтому у класса есть Jackson-билдер.
 */
@Value
@Builder
@Jacksonized
@AllArgsConstructor
public class StepCommandEvent {

    UUID messageId;
    UUID sessionId;
    int stepIndex;
    int itemIndex;
    String stepName;
    int attempt;

    public StepCommandEvent withAttempt(int newAttempt) {
        return new StepCommandEvent(messageId, sessionId, stepIndex, itemIndex, stepName, newAttempt);
    }
}
