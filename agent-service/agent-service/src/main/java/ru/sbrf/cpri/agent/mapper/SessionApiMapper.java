package ru.sbrf.cpri.agent.mapper;

import org.mapstruct.Mapper;
import ru.sbrf.cpri.agent.api.dto.SessionResponseDto;
import ru.sbrf.cpri.agent.api.dto.TaskResponseDto;
import ru.sbrf.cpri.agent.domain.model.SessionSummary;
import ru.sbrf.cpri.agent.domain.model.TaskView;

/** Domain → API для сессий и задач. */
@Mapper(config = DefaultMapperConfig.class)
public interface SessionApiMapper {

    SessionResponseDto toDto(SessionSummary summary);

    TaskResponseDto toDto(TaskView task);
}
