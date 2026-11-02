package ru.sbrf.cpri.agent.domain.model;

import java.time.Instant;
import java.util.UUID;
import lombok.Value;
import ru.sbrf.cpri.agent.enums.MessageRole;

/** Реплика в истории: сообщение пользователя или ответ агента. */
@Value
public class HistoryEntry {

    UUID id;
    MessageRole role;
    String text;
    Instant createdAt;
}
