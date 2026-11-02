package ru.sbrf.cpri.agent.exceptions;

/** Основной сервис отказал по бизнес-причине (например, 409 или 422): повтор не поможет, пользователю нужно объяснить причину. */
public class ActionRejectedException extends RuntimeException {

    public ActionRejectedException(String reason) {
        super(reason);
    }
}
