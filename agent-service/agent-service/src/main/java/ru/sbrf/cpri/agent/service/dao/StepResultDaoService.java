package ru.sbrf.cpri.agent.service.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import ru.sbrf.cpri.agent.domain.dto.StepResultDto;

/** Доступ к результатам шагов. */
public interface StepResultDaoService {

    Optional<StepResultDto> find(UUID messageId, int stepIndex, int itemIndex);

    /** Сохраняет результат; новому результату присваивается следующий порядковый номер сообщения. */
    StepResultDto save(StepResultDto result);

    List<StepResultDto> findByMessage(UUID messageId);
}
