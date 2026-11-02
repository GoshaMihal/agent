package ru.sbrf.cpri.agent.engine;

import ru.sbrf.cpri.agent.domain.dto.MessageDto;
import ru.sbrf.cpri.agent.domain.dto.SessionDto;
import ru.sbrf.cpri.agent.domain.model.MessageResult;
import ru.sbrf.cpri.agent.enums.ErrorCode;

/** Завершение обработки сообщения: DONE с итогом или FAILED с ошибкой, замок сессии снимается. */
public interface MessageFinisher {

    /** Сообщение обработано: статус DONE с итогом, замок сессии снимается. */
    void finish(MessageDto message, SessionDto session, MessageResult result);

    /** Сообщение не обработано: статус FAILED с кодом ошибки, замок сессии снимается. */
    void fail(MessageDto message, SessionDto session, ErrorCode code, String text);
}
