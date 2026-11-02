package ru.sbrf.cpri.agent.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Сессия занята обработкой предыдущего сообщения. */
@ResponseStatus(HttpStatus.CONFLICT)
public class SessionBusyException extends RuntimeException {

    public SessionBusyException(String message) {
        super(message);
    }
}
