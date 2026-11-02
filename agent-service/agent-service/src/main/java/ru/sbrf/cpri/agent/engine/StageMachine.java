package ru.sbrf.cpri.agent.engine;

import ru.sbrf.cpri.agent.domain.dto.SessionDto;
import ru.sbrf.cpri.agent.enums.Scope;
import ru.sbrf.cpri.agent.task.spi.ExitDecision;
import ru.sbrf.cpri.agent.task.spi.SessionStateView;
import ru.sbrf.cpri.agent.task.spi.StageDefinition;
import ru.sbrf.cpri.agent.task.spi.TaskDefinition;
import ru.sbrf.cpri.agent.task.spi.Transition;

/** Этапы задачи: переход после сообщения, проверка выхода и переход к следующему этапу или завершение задачи. */
public interface StageMachine {

    /** Что делать этапу после сообщения: решает код этапа. */
    Transition evaluate(StageDefinition stage, SessionStateView state);

    /** Можно ли завершить этап или задачу по просьбе пользователя. */
    ExitDecision exitCheck(StageDefinition stage, SessionStateView state, Scope scope);

    /** Завершает этап или задачу: сессия переходит к следующему этапу либо в FINISHED. true — задача завершена. */
    boolean advance(TaskDefinition task, SessionDto session, Scope scope);
}
