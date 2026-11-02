package ru.sbrf.cpri.agent.service;

import java.util.List;
import java.util.UUID;
import ru.sbrf.cpri.agent.domain.model.CreateSessionResult;
import ru.sbrf.cpri.agent.domain.model.SessionSummary;

/** Сессии пользователя: создание по свободному тексту, список, удаление. */
public interface SessionService {

    /** Определяет задачу и создаёт сессию с первым сообщением либо возвращает уточняющий вопрос без сессии. */
    CreateSessionResult create(String userId, String text);

    List<SessionSummary> list(String userId);

    void delete(String userId, UUID sessionId);
}
