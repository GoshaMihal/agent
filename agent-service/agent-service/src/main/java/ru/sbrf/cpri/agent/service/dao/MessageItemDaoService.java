package ru.sbrf.cpri.agent.service.dao;

import java.util.List;
import java.util.UUID;
import ru.sbrf.cpri.agent.domain.dto.MessageItemDto;

/** Доступ к элементам цикла. */
public interface MessageItemDaoService {

    List<MessageItemDto> saveAll(List<MessageItemDto> items);

    MessageItemDto save(MessageItemDto item);

    /** Элементы сообщения по порядку. */
    List<MessageItemDto> findByMessage(UUID messageId);

    /** Передаёт все элементы другому сообщению: цикл возобновляет следующее сообщение пользователя. */
    void moveItems(UUID fromMessageId, UUID toMessageId);
}
