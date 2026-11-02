package ru.sbrf.cpri.agent.service.dao.impl;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.sbrf.cpri.agent.domain.dto.StepResultDto;
import ru.sbrf.cpri.agent.mapper.StepResultMapper;
import ru.sbrf.cpri.agent.repository.StepResultRepository;
import ru.sbrf.cpri.agent.service.dao.StepResultDaoService;

@Service
@RequiredArgsConstructor
public class StepResultDaoServiceImpl implements StepResultDaoService {

    private final StepResultRepository repository;
    private final StepResultMapper mapper;

    @Override
    public Optional<StepResultDto> find(UUID messageId, int stepIndex, int itemIndex) {
        return repository.findByMessageIdAndStepIndexAndItemIndex(messageId, stepIndex, itemIndex).map(mapper::toDto);
    }

    @Override
    public StepResultDto save(StepResultDto result) {
        if (result.getSeq() == null) {
            result.setSeq(repository.countByMessageId(result.getMessageId()) + 1);
        }
        return mapper.toDto(repository.saveAndFlush(mapper.toEntity(result)));
    }

    @Override
    public List<StepResultDto> findByMessage(UUID messageId) {
        return repository.findByMessageIdOrderBySeqAsc(messageId).stream().map(mapper::toDto).toList();
    }
}
