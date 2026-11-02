package ru.sbrf.cpri.agent.enums;

/** Намерение пользователя (результат detect_intent). CONFIRM и DECLINE возможны только в AWAITING_CONFIRMATION. */
public enum Intent {
    DIALOG, QUESTION, FINISH_STAGE, FINISH_TASK, CONFIRM, DECLINE
}
