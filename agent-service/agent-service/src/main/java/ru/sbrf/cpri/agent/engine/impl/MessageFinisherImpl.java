package ru.sbrf.cpri.agent.engine.impl;

import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.domain.dto.MessageDto;
import ru.sbrf.cpri.agent.domain.dto.SessionDto;
import ru.sbrf.cpri.agent.domain.model.MessageResult;
import ru.sbrf.cpri.agent.engine.MessageFinisher;
import ru.sbrf.cpri.agent.enums.ErrorCode;
import ru.sbrf.cpri.agent.enums.MessageStatus;
import ru.sbrf.cpri.agent.service.dao.MessageDaoService;
import ru.sbrf.cpri.agent.service.dao.SessionDaoService;

/** Завершение обработки сообщения: DONE с итогом или FAILED с ошибкой, замок сессии снимается. */
@Slf4j
@Component
@RequiredArgsConstructor
public class MessageFinisherImpl implements MessageFinisher {

    private final MessageDaoService messages;
    private final SessionDaoService sessions;

    @Override
    public void finish(MessageDto message, SessionDto session, MessageResult result) {
        message.setStatus(MessageStatus.DONE);
        message.setResult(result);
        message.setFinishedAt(Instant.now());
        messages.save(message);
        sessions.save(session);
        sessions.releaseLock(session.getId(), message.getId());
        log.info("Сообщение {} обработано, этап {}", message.getId(), result.getStage());
    }

    @Override
    public void fail(MessageDto message, SessionDto session, ErrorCode code, String text) {
        message.setStatus(MessageStatus.FAILED);
        message.setErrorCode(code);
        message.setErrorText(text);
        message.setFinishedAt(Instant.now());
        messages.save(message);
        sessions.releaseLock(session.getId(), message.getId());
        log.warn("Сообщение {} не обработано: {} {}", message.getId(), code, text);
    }
}
