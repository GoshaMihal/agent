package ru.sbrf.cpri.agent.service.dao.impl;

import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.sbrf.cpri.agent.domain.dto.SessionStateDto;
import ru.sbrf.cpri.agent.mapper.SessionStateMapper;
import ru.sbrf.cpri.agent.repository.SessionStateRepository;
import ru.sbrf.cpri.agent.service.dao.SessionStateDaoService;

@Service
@RequiredArgsConstructor
public class SessionStateDaoServiceImpl implements SessionStateDaoService {

    private final SessionStateRepository repository;
    private final SessionStateMapper mapper;

    @Override
    public Optional<SessionStateDto> load(UUID sessionId) {
        return repository.findBySessionId(sessionId).map(mapper::toDto);
    }

    @Override
    public SessionStateDto save(SessionStateDto state) {
        return mapper.toDto(repository.saveAndFlush(mapper.toEntity(state)));
    }
}
