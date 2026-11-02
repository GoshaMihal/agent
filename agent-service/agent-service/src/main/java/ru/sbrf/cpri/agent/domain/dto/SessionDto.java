package ru.sbrf.cpri.agent.domain.dto;

import java.util.UUID;
import ru.sbrf.cpri.agent.enums.StageState;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

/** Сессия пользователя. */
@Data
@NoArgsConstructor
@SuperBuilder(toBuilder = true)
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class SessionDto extends BaseDto {

    private String userId;
    private String taskId;
    private String stage;
    private StageState stageState;
    /** Замок: сообщение, которое обрабатывается сейчас. */
    private UUID activeMessageId;
    private Long version;
}
