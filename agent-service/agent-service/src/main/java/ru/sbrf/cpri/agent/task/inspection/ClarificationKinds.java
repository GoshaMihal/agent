package ru.sbrf.cpri.agent.task.inspection;

/** Виды уточнений обследования (PendingQuestion.kind). */
public final class ClarificationKinds {

    /** Какой из похожих шагов имелся в виду или шаг не найден. */
    public static final String CHOOSE_STEP = "CHOOSE_STEP";
    /** Значение не подходит к вариантам шага. */
    public static final String ASK_OPTION = "ASK_OPTION";
    /** Для числового шага нужно число. */
    public static final String ASK_NUMBER = "ASK_NUMBER";
    /** Для текстового шага или даты значение не названо. */
    public static final String ASK_TEXT = "ASK_TEXT";

    private ClarificationKinds() {
    }
}
