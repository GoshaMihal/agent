package ru.sbrf.cpri.agent.mapper;

import org.mapstruct.Mapper;
import ru.sbrf.cpri.agent.domain.dto.SessionStateDto;
import ru.sbrf.cpri.agent.domain.entity.SessionState;

/** Entity ↔ Domain DTO для SessionState. */
@Mapper(config = DefaultMapperConfig.class, uses = JsonMapping.class)
public interface SessionStateMapper {

    SessionStateDto toDto(SessionState entity);

    SessionState toEntity(SessionStateDto dto);
}
