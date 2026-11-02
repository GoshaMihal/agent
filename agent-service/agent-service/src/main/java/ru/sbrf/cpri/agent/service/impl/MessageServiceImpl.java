package ru.sbrf.cpri.agent.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.sbrf.cpri.agent.domain.dto.MessageDto;
import ru.sbrf.cpri.agent.domain.dto.SessionDto;
import ru.sbrf.cpri.agent.domain.model.HistoryEntry;
import ru.sbrf.cpri.agent.domain.model.MessageStatusView;
import ru.sbrf.cpri.agent.engine.LoopCoordinator;
import ru.sbrf.cpri.agent.engine.MessageProcessor;
import ru.sbrf.cpri.agent.engine.ResultComposer;
import ru.sbrf.cpri.agent.enums.MessageRole;
import ru.sbrf.cpri.agent.enums.MessageStatus;
import ru.sbrf.cpri.agent.enums.StageState;
import ru.sbrf.cpri.agent.exceptions.BadRequestException;
import ru.sbrf.cpri.agent.exceptions.NotFoundException;
import ru.sbrf.cpri.agent.exceptions.SessionBusyException;
import ru.sbrf.cpri.agent.exceptions.SessionFinishedException;
import ru.sbrf.cpri.agent.service.MessageService;
import ru.sbrf.cpri.agent.service.dao.MessageDaoService;
import ru.sbrf.cpri.agent.service.dao.SessionDaoService;
import ru.sbrf.cpri.agent.service.dao.StepResultDaoService;

@Service
@RequiredArgsConstructor
public class MessageServiceImpl implements MessageService {

    private final SessionDaoService sessions;
    private final MessageDaoService messages;
    private final StepResultDaoService results;
    private final LoopCoordinator loops;
    private final ResultComposer composer;
    private final MessageProcessor processor;

    @Override
    @Transactional
    public MessageDto accept(String userId, UUID sessionId, String text) {
        if (text == null || text.isBlank()) {
            throw new BadRequestException("Текст сообщения пуст");
        }
        SessionDto session = ownSession(userId, sessionId);
        if (session.getStageState() == StageState.FINISHED) {
            throw new SessionFinishedException("Задача завершена: для новой задачи создайте новую сессию");
        }
        if (session.getActiveMessageId() != null) {
            throw new SessionBusyException("Сессия занята обработкой предыдущего сообщения");
        }
        MessageDto message = messages.save(MessageDto.builder().sessionId(sessionId).role(MessageRole.USER).text(text)
                .status(MessageStatus.QUEUED).build());
        // Атомарный захват: если сообщение успело занять сессию параллельно, транзакция откатывается и ответ 409.
        if (!sessions.tryAcquireLock(sessionId, message.getId())) {
            throw new SessionBusyException("Сессия занята обработкой предыдущего сообщения");
        }
        processor.start(message);
        return message;
    }

    @Override
    @Transactional(readOnly = true)
    public MessageStatusView status(String userId, UUID sessionId, UUID messageId) {
        ownSession(userId, sessionId);
        MessageDto message = messages.findByIdAndSession(messageId, sessionId)
                .orElseThrow(() -> new NotFoundException("Сообщение не найдено"));
        return new MessageStatusView(message, composer.steps(message, results.findByMessage(messageId), loops.all(messageId)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<HistoryEntry> history(String userId, UUID sessionId) {
        ownSession(userId, sessionId);
        List<HistoryEntry> entries = new ArrayList<>();
        for (MessageDto message : messages.findBySession(sessionId)) {
            entries.add(new HistoryEntry(message.getId(), MessageRole.USER, message.getText(), message.getCreatedAt()));
            if (message.getResult() != null && message.getResult().getReply() != null && !message.getResult().getReply().isBlank()) {
                entries.add(new HistoryEntry(message.getId(), MessageRole.AGENT, message.getResult().getReply(), message.getFinishedAt()));
            }
        }
        return entries;
    }

    private SessionDto ownSession(String userId, UUID sessionId) {
        return sessions.findById(sessionId).filter(s -> s.getUserId().equals(userId))
                .orElseThrow(() -> new NotFoundException("Сессия не найдена"));
    }
}
