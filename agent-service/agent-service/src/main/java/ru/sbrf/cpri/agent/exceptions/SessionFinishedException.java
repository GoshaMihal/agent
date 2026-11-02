package ru.sbrf.cpri.agent.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Задача сессии уже завершена: для новой задачи нужна новая сессия. */
@ResponseStatus(HttpStatus.GONE)
public class SessionFinishedException extends RuntimeException {

    public SessionFinishedException(String message) {
        super(message);
    }
}
