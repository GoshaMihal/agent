package ru.sbrf.cpri.agent.domain.dto;

import java.time.Instant;
import java.util.UUID;
import ru.sbrf.cpri.agent.enums.StepOutcomeKind;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

/** Результат одного шага сообщения. */
@Data
@NoArgsConstructor
@SuperBuilder(toBuilder = true)
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class StepResultDto extends BaseDto {

    private UUID messageId;
    private Integer seq;
    private Integer stepIndex;
    private Integer itemIndex;
    private String stepName;
    private StepOutcomeKind outcomeKind;
    private String negativeKind;
    private Integer attempt;
    /** Исход шага в json: данные, элементы цикла, изменение состояния. */
    private String result;
    private Instant startedAt;
    private Instant finishedAt;
}
