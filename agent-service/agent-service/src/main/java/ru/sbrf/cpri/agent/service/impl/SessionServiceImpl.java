package ru.sbrf.cpri.agent.service.impl;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import ru.sbrf.cpri.agent.domain.dto.MessageDto;
import ru.sbrf.cpri.agent.domain.dto.SessionDto;
import ru.sbrf.cpri.agent.domain.model.CreateSessionResult;
import ru.sbrf.cpri.agent.domain.model.CreatedSessionResult;
import ru.sbrf.cpri.agent.domain.model.SessionSummary;
import ru.sbrf.cpri.agent.domain.model.TaskView;
import ru.sbrf.cpri.agent.domain.model.UnclearSessionResult;
import ru.sbrf.cpri.agent.engine.MessageProcessor;
import ru.sbrf.cpri.agent.engine.TaskSelector;
import ru.sbrf.cpri.agent.engine.TaskStateManager;
import ru.sbrf.cpri.agent.enums.MessageRole;
import ru.sbrf.cpri.agent.enums.MessageStatus;
import ru.sbrf.cpri.agent.enums.StageState;
import ru.sbrf.cpri.agent.exceptions.BadRequestException;
import ru.sbrf.cpri.agent.exceptions.NotFoundException;
import ru.sbrf.cpri.agent.exceptions.SessionBusyException;
import ru.sbrf.cpri.agent.service.SessionService;
import ru.sbrf.cpri.agent.service.dao.MessageDaoService;
import ru.sbrf.cpri.agent.service.dao.SessionDaoService;
import ru.sbrf.cpri.agent.task.TaskRegistry;
import ru.sbrf.cpri.agent.task.spi.TaskDefinition;

@Service
@RequiredArgsConstructor
public class SessionServiceImpl implements SessionService {

    private final TaskSelector selector;
    private final TaskRegistry registry;
    private final SessionDaoService sessions;
    private final MessageDaoService messages;
    private final TaskStateManager states;
    private final MessageProcessor processor;
    private final TransactionTemplate transaction;

    /** Обращение к модели идёт вне транзакции БД: транзакция открывается, только когда задача уже определена. */
    @Override
    public CreateSessionResult create(String userId, String text) {
        if (text == null || text.isBlank()) {
            throw new BadRequestException("Текст сообщения пуст");
        }
        Optional<TaskDefinition> task = selector.select(text);
        if (task.isEmpty()) {
            List<TaskView> tasks = registry.all().stream().map(t -> new TaskView(t.id(), t.title())).toList();
            return new UnclearSessionResult(unclearReply(tasks), tasks);
        }
        return transaction.execute(status -> createSession(userId, text, task.get()));
    }

    private CreateSessionResult createSession(String userId, String text, TaskDefinition task) {
        SessionDto session = sessions.save(SessionDto.builder().userId(userId).taskId(task.id())
                .stage(registry.firstStage(task).id()).stageState(StageState.ACTIVE).build());
        states.create(session.getId());
        MessageDto message = messages.save(MessageDto.builder().sessionId(session.getId()).role(MessageRole.USER).text(text)
                .status(MessageStatus.QUEUED).build());
        if (!sessions.tryAcquireLock(session.getId(), message.getId())) {
            throw new SessionBusyException("Новая сессия не должна быть занята");
        }
        processor.start(message);
        return new CreatedSessionResult(session.getId(), new TaskView(task.id(), task.title()), message.getId());
    }

    @Override
    public List<SessionSummary> list(String userId) {
        return sessions.findByUser(userId).stream().map(s -> new SessionSummary(s.getId(), s.getTaskId(),
                registry.find(s.getTaskId()).map(TaskDefinition::title).orElse(s.getTaskId()), s.getStage(), s.getStageState(),
                s.getCreatedAt(), s.getActiveMessageId() != null)).toList();
    }

    @Override
    public void delete(String userId, UUID sessionId) {
        SessionDto session = sessions.findById(sessionId).filter(s -> s.getUserId().equals(userId))
                .orElseThrow(() -> new NotFoundException("Сессия не найдена"));
        if (session.getActiveMessageId() != null) {
            throw new SessionBusyException("Сессия занята обработкой сообщения");
        }
        sessions.markDeleted(sessionId);
    }

    private static String unclearReply(List<TaskView> tasks) {
        StringBuilder sb = new StringBuilder("Не понял, что нужно сделать. Я могу помочь с задачами: ");
        for (int i = 0; i < tasks.size(); i++) {
            sb.append(i == 0 ? "" : "; ").append(tasks.get(i).getTitle());
        }
        return sb.append(". Что выбираете?").toString();
    }
}
