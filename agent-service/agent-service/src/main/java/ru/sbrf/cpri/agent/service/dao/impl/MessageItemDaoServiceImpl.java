package ru.sbrf.cpri.agent.service.dao.impl;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.sbrf.cpri.agent.domain.dto.MessageItemDto;
import ru.sbrf.cpri.agent.mapper.MessageItemMapper;
import ru.sbrf.cpri.agent.repository.MessageItemRepository;
import ru.sbrf.cpri.agent.service.dao.MessageItemDaoService;

@Service
@RequiredArgsConstructor
public class MessageItemDaoServiceImpl implements MessageItemDaoService {

    private final MessageItemRepository repository;
    private final MessageItemMapper mapper;

    @Override
    public List<MessageItemDto> saveAll(List<MessageItemDto> items) {
        return repository.saveAllAndFlush(items.stream().map(mapper::toEntity).toList()).stream().map(mapper::toDto).toList();
    }

    @Override
    public MessageItemDto save(MessageItemDto item) {
        return mapper.toDto(repository.saveAndFlush(mapper.toEntity(item)));
    }

    @Override
    public List<MessageItemDto> findByMessage(UUID messageId) {
        return repository.findByMessageIdOrderByItemIndexAsc(messageId).stream().map(mapper::toDto).toList();
    }

    @Override
    @Transactional
    public void moveItems(UUID fromMessageId, UUID toMessageId) {
        repository.moveItems(fromMessageId, toMessageId);
    }
}
