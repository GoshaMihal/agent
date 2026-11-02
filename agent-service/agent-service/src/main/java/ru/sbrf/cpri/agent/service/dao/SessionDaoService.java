package ru.sbrf.cpri.agent.service.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import ru.sbrf.cpri.agent.domain.dto.SessionDto;

/** Доступ к сессиям и их замку. */
public interface SessionDaoService {

    Optional<SessionDto> findById(UUID id);

    List<SessionDto> findByUser(String userId);

    SessionDto save(SessionDto session);

    /** Логическое удаление. */
    void markDeleted(UUID id);

    /** Атомарно занимает сессию сообщением; false — сессия уже занята. */
    boolean tryAcquireLock(UUID sessionId, UUID messageId);

    void releaseLock(UUID sessionId, UUID messageId);
}
