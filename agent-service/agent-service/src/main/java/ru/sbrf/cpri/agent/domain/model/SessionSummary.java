package ru.sbrf.cpri.agent.domain.model;

import java.time.Instant;
import java.util.UUID;
import lombok.Value;
import ru.sbrf.cpri.agent.enums.StageState;

/** Сессия в списке пользователя. */
@Value
public class SessionSummary {

    UUID id;
    String taskId;
    String title;
    String stage;
    StageState stageState;
    Instant createdAt;
    boolean busy;
}
