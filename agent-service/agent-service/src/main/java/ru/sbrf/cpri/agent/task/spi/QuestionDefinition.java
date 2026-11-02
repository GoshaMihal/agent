package ru.sbrf.cpri.agent.task.spi;

import lombok.Value;

/**
 * Вопрос по задаче: пользователь спрашивает, агент отвечает. Только читает: шаги вопроса не меняют состояние этапа.
 * Ответ приходит в {@code reply} данных последнего шага.
 */
@Value
public class QuestionDefinition {

    String name;
    String description;
    StepChain steps;
}
