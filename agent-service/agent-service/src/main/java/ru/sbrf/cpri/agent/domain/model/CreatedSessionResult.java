package ru.sbrf.cpri.agent.domain.model;

import java.util.UUID;
import lombok.Value;

/** Сессия создана, первое сообщение поставлено в очередь. */
@Value
public class CreatedSessionResult implements CreateSessionResult {

    UUID sessionId;
    TaskView task;
    UUID messageId;
}
