package ru.sbrf.cpri.agent.task.spi;

import lombok.Value;

/** Ограничений нет: выполняется действие этапа, затем завершение. */
@Value
public class AllowedExitDecision implements ExitDecision {
}
