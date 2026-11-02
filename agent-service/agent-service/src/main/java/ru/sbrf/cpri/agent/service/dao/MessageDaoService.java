package ru.sbrf.cpri.agent.service.dao;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import ru.sbrf.cpri.agent.domain.dto.MessageDto;
import ru.sbrf.cpri.agent.enums.MessageStatus;

/** Доступ к сообщениям. */
public interface MessageDaoService {

    Optional<MessageDto> findById(UUID id);

    Optional<MessageDto> findByIdAndSession(UUID id, UUID sessionId);

    List<MessageDto> findBySession(UUID sessionId);

    MessageDto save(MessageDto message);

    /** Сообщения в указанных статусах, которые не обновлялись с момента {@code before}. */
    List<MessageDto> findStale(Collection<MessageStatus> statuses, Instant before);
}
