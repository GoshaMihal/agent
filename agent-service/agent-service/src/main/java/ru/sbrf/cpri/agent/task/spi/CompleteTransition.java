package ru.sbrf.cpri.agent.task.spi;

import lombok.Value;
import ru.sbrf.cpri.agent.enums.Scope;

/** Завершить этап или задачу без подтверждения. */
@Value
public class CompleteTransition implements Transition {

    Scope scope;
}
