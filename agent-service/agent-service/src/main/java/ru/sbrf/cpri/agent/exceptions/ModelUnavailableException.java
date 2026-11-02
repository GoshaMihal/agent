package ru.sbrf.cpri.agent.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Модель недоступна. При создании сессии — 503, внутри шага — технический сбой с повтором. */
@ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
public class ModelUnavailableException extends RuntimeException {

    public ModelUnavailableException(String message) {
        super(message);
    }

    public ModelUnavailableException(String message, Throwable cause) {
        super(message);
        initCause(cause);
    }
}
