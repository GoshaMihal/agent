package ru.sbrf.cpri.agent.engine;

import java.util.Optional;
import ru.sbrf.cpri.agent.task.spi.TaskDefinition;

/** Определяет задачу по свободному тексту при создании сессии: форсированная функция select_task. */
public interface TaskSelector {

    /** Задача, которую назвал пользователь; пусто, если модель не уверена. */
    Optional<TaskDefinition> select(String text);
}
