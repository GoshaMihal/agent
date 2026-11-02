package ru.sbrf.cpri.agent.service.dao.impl;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.sbrf.cpri.agent.domain.dto.SessionDto;
import ru.sbrf.cpri.agent.domain.entity.Session;
import ru.sbrf.cpri.agent.mapper.SessionMapper;
import ru.sbrf.cpri.agent.repository.SessionRepository;
import ru.sbrf.cpri.agent.service.dao.SessionDaoService;

@Service
@RequiredArgsConstructor
public class SessionDaoServiceImpl implements SessionDaoService {

    private final SessionRepository repository;
    private final SessionMapper mapper;

    @Override
    public Optional<SessionDto> findById(UUID id) {
        return repository.findByIdAndIsDeletedFalse(id).map(mapper::toDto);
    }

    @Override
    public List<SessionDto> findByUser(String userId) {
        return repository.findByUserIdAndIsDeletedFalseOrderByCreatedAtDesc(userId).stream().map(mapper::toDto).toList();
    }

    @Override
    public SessionDto save(SessionDto session) {
        return mapper.toDto(repository.saveAndFlush(mapper.toEntity(session)));
    }

    @Override
    public void markDeleted(UUID id) {
        repository.findById(id).ifPresent(s -> {
            s.setIsDeleted(Boolean.TRUE);
            repository.saveAndFlush(s);
        });
    }

    @Override
    @Transactional
    public boolean tryAcquireLock(UUID sessionId, UUID messageId) {
        return repository.tryLock(sessionId, messageId) == 1;
    }

    @Override
    @Transactional
    public void releaseLock(UUID sessionId, UUID messageId) {
        repository.unlock(sessionId, messageId);
    }
}
