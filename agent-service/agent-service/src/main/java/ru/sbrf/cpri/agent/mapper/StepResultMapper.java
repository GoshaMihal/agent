package ru.sbrf.cpri.agent.mapper;

import org.mapstruct.Mapper;
import ru.sbrf.cpri.agent.domain.dto.StepResultDto;
import ru.sbrf.cpri.agent.domain.entity.StepResult;

/** Entity ↔ Domain DTO для StepResult. */
@Mapper(config = DefaultMapperConfig.class, uses = JsonMapping.class)
public interface StepResultMapper {

    StepResultDto toDto(StepResult entity);

    StepResult toEntity(StepResultDto dto);
}
