package ru.sbrf.cpri.agent.task.spi;

import lombok.Value;
import ru.sbrf.cpri.agent.enums.Scope;

/** Остановиться и ждать подтверждения; после «да» выполняется завершение указанной области. */
@Value
public class AskConfirmationTransition implements Transition {

    String text;
    Scope scope;
}
