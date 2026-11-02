package ru.sbrf.cpri.agent.engine;

import java.time.Instant;
import ru.sbrf.cpri.agent.domain.dto.StepResultDto;
import ru.sbrf.cpri.agent.kafka.dto.StepCommandEvent;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/** Исход шага ↔ запись step_results: по сохранённому исходу завершённый шаг при повторе не выполняется заново. */
public interface StepResultCodec {

    /** Исход шага в запись step_results. */
    StepResultDto encode(StepCommandEvent cmd, StepOutcome outcome, Instant startedAt);

    /** Исход шага по сохранённой записи. */
    StepOutcome decode(StepResultDto dto);
}
