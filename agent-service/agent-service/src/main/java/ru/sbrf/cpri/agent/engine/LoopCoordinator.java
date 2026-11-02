package ru.sbrf.cpri.agent.engine;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import ru.sbrf.cpri.agent.domain.dto.MessageItemDto;
import ru.sbrf.cpri.agent.enums.ItemStatus;
import ru.sbrf.cpri.agent.task.spi.LoopItem;

/** Цикл по элементам: элементы лежат в message_items и обрабатываются по одному, строго последовательно. */
public interface LoopCoordinator {

    /** Сохраняет элементы цикла, которые вернул шаг-разбиение. */
    List<MessageItemDto> createItems(UUID messageId, List<LoopItem> loopItems);

    List<MessageItemDto> all(UUID messageId);

    Optional<MessageItemDto> find(UUID messageId, int itemIndex);

    /** Первый необработанный элемент: DONE, SKIPPED_BY_USER и ожидающие уточнения пропускаются. */
    Optional<MessageItemDto> nextPending(UUID messageId);

    /** Меняет статус элемента и сохраняет его. */
    MessageItemDto mark(MessageItemDto item, ItemStatus status);

    MessageItemDto save(MessageItemDto item);

    /** Следующее сообщение пользователя возобновляет приостановленный цикл: элементы переходят к нему. */
    void adopt(UUID fromMessageId, UUID toMessageId);
}
