package ru.sbrf.cpri.agent.exceptions;

/** Технический сбой функции шага: шаг повторяется с задержкой, после исчерпания повторов сообщение получает FAILED. */
public class StepFailedException extends RuntimeException {

    public StepFailedException(String message) {
        super(message);
    }

    public StepFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}
