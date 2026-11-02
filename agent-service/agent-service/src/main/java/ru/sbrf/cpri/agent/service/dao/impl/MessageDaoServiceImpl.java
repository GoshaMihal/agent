package ru.sbrf.cpri.agent.service.dao.impl;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.sbrf.cpri.agent.domain.dto.MessageDto;
import ru.sbrf.cpri.agent.enums.MessageStatus;
import ru.sbrf.cpri.agent.mapper.MessageMapper;
import ru.sbrf.cpri.agent.repository.MessageRepository;
import ru.sbrf.cpri.agent.service.dao.MessageDaoService;

@Service
@RequiredArgsConstructor
public class MessageDaoServiceImpl implements MessageDaoService {

    private final MessageRepository repository;
    private final MessageMapper mapper;

    @Override
    public Optional<MessageDto> findById(UUID id) {
        return repository.findById(id).map(mapper::toDto);
    }

    @Override
    public Optional<MessageDto> findByIdAndSession(UUID id, UUID sessionId) {
        return repository.findByIdAndSessionId(id, sessionId).map(mapper::toDto);
    }

    @Override
    public List<MessageDto> findBySession(UUID sessionId) {
        return repository.findBySessionIdOrderByCreatedAtAsc(sessionId).stream().map(mapper::toDto).toList();
    }

    @Override
    public MessageDto save(MessageDto message) {
        return mapper.toDto(repository.saveAndFlush(mapper.toEntity(message)));
    }

    @Override
    public List<MessageDto> findStale(Collection<MessageStatus> statuses, Instant before) {
        return repository.findByStatusInAndUpdatedAtBefore(statuses, before).stream().map(mapper::toDto).toList();
    }
}
