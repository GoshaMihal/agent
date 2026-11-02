package ru.sbrf.cpri.agent.mapper;

import org.mapstruct.Mapper;
import ru.sbrf.cpri.agent.api.dto.CreateSessionResponseDto;
import ru.sbrf.cpri.agent.api.dto.CreateSessionResultDto;
import ru.sbrf.cpri.agent.api.dto.TaskChoiceResponseDto;
import ru.sbrf.cpri.agent.domain.model.CreateSessionResult;
import ru.sbrf.cpri.agent.domain.model.CreatedSessionResult;
import ru.sbrf.cpri.agent.domain.model.UnclearSessionResult;

/** Domain → API для результата создания сессии. */
@Mapper(config = DefaultMapperConfig.class, uses = SessionApiMapper.class)
public interface CreateSessionApiMapper {

    CreateSessionResponseDto toDto(CreatedSessionResult created);

    TaskChoiceResponseDto toDto(UnclearSessionResult unclear);

    default CreateSessionResultDto toDto(CreateSessionResult result) {
        return result instanceof CreatedSessionResult created ? toDto(created) : toDto((UnclearSessionResult) result);
    }
}
