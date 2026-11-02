package ru.sbrf.cpri.agent.task.spi;

import lombok.Value;

/** Условие выхода не выполнено: агент сообщает подсказку, состояние не меняется. */
@Value
public class BlockedExitDecision implements ExitDecision {

    String hint;
}
