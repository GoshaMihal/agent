package ru.sbrf.cpri.agent.service.dao;

import java.util.Optional;
import java.util.UUID;
import ru.sbrf.cpri.agent.domain.dto.SessionStateDto;

/** Доступ к состоянию задачи сессии. */
public interface SessionStateDaoService {

    Optional<SessionStateDto> load(UUID sessionId);

    SessionStateDto save(SessionStateDto state);
}
