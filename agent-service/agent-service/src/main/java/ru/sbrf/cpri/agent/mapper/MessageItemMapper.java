package ru.sbrf.cpri.agent.mapper;

import org.mapstruct.Mapper;
import ru.sbrf.cpri.agent.domain.dto.MessageItemDto;
import ru.sbrf.cpri.agent.domain.entity.MessageItem;

/** Entity ↔ Domain DTO для MessageItem. */
@Mapper(config = DefaultMapperConfig.class, uses = JsonMapping.class)
public interface MessageItemMapper {

    MessageItemDto toDto(MessageItem entity);

    MessageItem toEntity(MessageItemDto dto);
}
