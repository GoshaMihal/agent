package ru.sbrf.cpri.agent.engine;

import ru.sbrf.cpri.agent.domain.dto.MessageDto;
import ru.sbrf.cpri.agent.domain.dto.SessionDto;
import ru.sbrf.cpri.agent.domain.dto.SessionStateDto;
import ru.sbrf.cpri.agent.task.spi.StepContext;

/** Собирает контекст шага: идентификаторы, ключ идемпотентности, состояние, результаты предыдущих шагов и элемент цикла. */
public interface StepContextFactory {

    /** Контекст шага: идентификаторы, ключ идемпотентности, состояние, результаты предыдущих шагов и элемент цикла. */
    StepContext create(SessionDto session, SessionStateDto state, MessageDto message, int stepIndex, int itemIndex, int attempt);
}
