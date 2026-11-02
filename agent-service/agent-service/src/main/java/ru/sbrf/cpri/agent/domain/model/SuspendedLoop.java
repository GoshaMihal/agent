package ru.sbrf.cpri.agent.domain.model;

import java.util.List;
import java.util.UUID;
import lombok.Value;

/** Приостановленный цикл: сообщение-владелец элементов и шаги, которые идут после цикла. */
@Value
public class SuspendedLoop {

    UUID ownerMessageId;
    List<String> afterSteps;

    public SuspendedLoop(UUID ownerMessageId, List<String> afterSteps) {
        this.ownerMessageId = ownerMessageId;
        this.afterSteps = afterSteps == null ? List.of() : List.copyOf(afterSteps);
    }
}
