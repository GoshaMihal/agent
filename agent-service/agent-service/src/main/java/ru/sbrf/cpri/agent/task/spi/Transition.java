package ru.sbrf.cpri.agent.task.spi;

import ru.sbrf.cpri.agent.enums.Scope;

/** Что делать этапу после обработанного сообщения: решает код разработчика над состоянием сессии. */
public sealed interface Transition permits StayTransition, AskConfirmationTransition, CompleteTransition {

    static Transition stay() {
        return new StayTransition();
    }

    static Transition askConfirmation(String text, Scope scope) {
        return new AskConfirmationTransition(text, scope);
    }

    static Transition complete(Scope scope) {
        return new CompleteTransition(scope);
    }
}
