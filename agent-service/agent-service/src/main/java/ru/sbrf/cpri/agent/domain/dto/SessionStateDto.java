package ru.sbrf.cpri.agent.domain.dto;

import java.util.Map;
import java.util.UUID;
import ru.sbrf.cpri.agent.domain.model.PendingQuestion;
import ru.sbrf.cpri.agent.domain.model.SuspendedLoop;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

/** Состояние задачи сессии: собранные данные по этапам и ожидание ответа. */
@Data
@NoArgsConstructor
@SuperBuilder(toBuilder = true)
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class SessionStateDto extends BaseDto {

    private UUID sessionId;
    /** Данные по этапам: этап → поле → значение. */
    private Map<String, Map<String, Object>> data;
    private PendingQuestion pendingQuestion;
    private SuspendedLoop suspendedLoop;
    private Map<String, Object> flags;
}
