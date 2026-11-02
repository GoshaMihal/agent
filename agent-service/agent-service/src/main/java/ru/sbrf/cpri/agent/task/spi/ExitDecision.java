package ru.sbrf.cpri.agent.task.spi;

/** Решение по просьбе пользователя завершить этап или задачу. */
public sealed interface ExitDecision permits AllowedExitDecision, BlockedExitDecision {

    static ExitDecision allowed() {
        return new AllowedExitDecision();
    }

    static ExitDecision blocked(String hint) {
        return new BlockedExitDecision(hint);
    }
}
