package ru.sbrf.cpri.agent.domain.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import ru.sbrf.cpri.agent.domain.model.MessageResult;
import ru.sbrf.cpri.agent.enums.ErrorCode;
import ru.sbrf.cpri.agent.enums.FlowKind;
import ru.sbrf.cpri.agent.enums.Intent;
import ru.sbrf.cpri.agent.enums.MessageRole;
import ru.sbrf.cpri.agent.enums.MessageStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

/** Сообщение сессии. */
@Data
@NoArgsConstructor
@SuperBuilder(toBuilder = true)
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class MessageDto extends BaseDto {

    private UUID sessionId;
    private MessageRole role;
    private String text;
    private MessageStatus status;
    private Intent intent;
    private FlowKind flow;
    /** Шаги основной цепочки; пусто, пока намерение не распознано. */
    private List<String> plan;
    private Integer loopIndex;
    private MessageResult result;
    private ErrorCode errorCode;
    private String errorText;
    private Instant finishedAt;
}
