package ru.sbrf.cpri.agent.engine;

/**
 * Шаг resolve_clarification: разбирает ответ на уточнение. Три исхода: ответ, прямое указание пропустить, всё остальное.
 * Как именно распознать ответ, решает {@link ru.sbrf.cpri.agent.task.spi.ClarificationHandler} задачи.
 */
public interface ClarificationStep extends PlatformStep {
}
