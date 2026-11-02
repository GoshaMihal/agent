package ru.sbrf.cpri.agent.mapper;

import org.mapstruct.Mapper;
import ru.sbrf.cpri.agent.domain.dto.SessionDto;
import ru.sbrf.cpri.agent.domain.entity.Session;

/** Entity ↔ Domain DTO для Session. */
@Mapper(config = DefaultMapperConfig.class, uses = JsonMapping.class)
public interface SessionMapper {

    SessionDto toDto(Session entity);

    Session toEntity(SessionDto dto);
}
