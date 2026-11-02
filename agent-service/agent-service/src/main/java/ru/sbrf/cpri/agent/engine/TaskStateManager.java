package ru.sbrf.cpri.agent.engine;

import java.util.Map;
import java.util.UUID;
import ru.sbrf.cpri.agent.domain.dto.SessionDto;
import ru.sbrf.cpri.agent.domain.dto.SessionStateDto;
import ru.sbrf.cpri.agent.task.spi.SessionStateView;

/** Состояние задачи: чтение для функций шагов и применение {@code statePatch} из исходов шагов. */
public interface TaskStateManager {

    SessionStateDto create(UUID sessionId);

    /** Состояние задачи; создаётся пустым, если ещё не сохранялось. */
    SessionStateDto load(UUID sessionId);

    SessionStateDto save(SessionStateDto state);

    /** Состояние только для чтения, которое видят функции шагов и этапы. */
    SessionStateView view(SessionDto session, SessionStateDto state);

    /**
     * Применяет изменение к данным: ключ без «/» относится к текущему этапу, «этап/поле» — к указанному, значение null
     * удаляет поле.
     */
    void applyPatch(SessionStateDto state, String currentStage, Map<String, Object> patch);
}
