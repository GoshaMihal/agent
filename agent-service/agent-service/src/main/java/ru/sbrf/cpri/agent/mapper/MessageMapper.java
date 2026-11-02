package ru.sbrf.cpri.agent.mapper;

import org.mapstruct.Mapper;
import ru.sbrf.cpri.agent.domain.dto.MessageDto;
import ru.sbrf.cpri.agent.domain.entity.Message;

/** Entity ↔ Domain DTO для Message. */
@Mapper(config = DefaultMapperConfig.class, uses = JsonMapping.class)
public interface MessageMapper {

    MessageDto toDto(Message entity);

    Message toEntity(MessageDto dto);
}
