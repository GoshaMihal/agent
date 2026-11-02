package ru.sbrf.cpri.agent.engine.impl;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.domain.dto.MessageItemDto;
import ru.sbrf.cpri.agent.engine.LoopCoordinator;
import ru.sbrf.cpri.agent.enums.ItemStatus;
import ru.sbrf.cpri.agent.service.dao.MessageItemDaoService;
import ru.sbrf.cpri.agent.task.spi.LoopItem;

/** Цикл по элементам: элементы лежат в message_items и обрабатываются по одному, строго последовательно. */
@Component
@RequiredArgsConstructor
public class LoopCoordinatorImpl implements LoopCoordinator {

    private final MessageItemDaoService items;

    @Override
    public List<MessageItemDto> createItems(UUID messageId, List<LoopItem> loopItems) {
        List<MessageItemDto> created = new ArrayList<>();
        for (int i = 0; i < loopItems.size(); i++) {
            created.add(MessageItemDto.builder().messageId(messageId).itemIndex(i).kind(loopItems.get(i).getKind())
                    .payload(new LinkedHashMap<>(loopItems.get(i).getPayload())).status(ItemStatus.PENDING)
                    .clarificationAttempts(0).build());
        }
        return items.saveAll(created);
    }

    @Override
    public List<MessageItemDto> all(UUID messageId) {
        return items.findByMessage(messageId);
    }

    @Override
    public Optional<MessageItemDto> find(UUID messageId, int itemIndex) {
        return all(messageId).stream().filter(i -> i.getItemIndex() == itemIndex).findFirst();
    }

    @Override
    public Optional<MessageItemDto> nextPending(UUID messageId) {
        return all(messageId).stream().filter(i -> i.getStatus() == ItemStatus.PENDING).findFirst();
    }

    @Override
    public MessageItemDto mark(MessageItemDto item, ItemStatus status) {
        item.setStatus(status);
        return items.save(item);
    }

    @Override
    public MessageItemDto save(MessageItemDto item) {
        return items.save(item);
    }

    @Override
    public void adopt(UUID fromMessageId, UUID toMessageId) {
        if (!fromMessageId.equals(toMessageId)) {
            items.moveItems(fromMessageId, toMessageId);
        }
    }
}
