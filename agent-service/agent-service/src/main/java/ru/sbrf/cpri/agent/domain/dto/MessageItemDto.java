package ru.sbrf.cpri.agent.domain.dto;

import java.util.Map;
import java.util.UUID;
import ru.sbrf.cpri.agent.enums.ItemStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

/** Элемент цикла. */
@Data
@NoArgsConstructor
@SuperBuilder(toBuilder = true)
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class MessageItemDto extends BaseDto {

    private UUID messageId;
    private Integer itemIndex;
    private String kind;
    private Map<String, Object> payload;
    private ItemStatus status;
    private Integer clarificationAttempts;
}
