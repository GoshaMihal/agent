package ru.sbrf.cpri.agent.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;
import java.time.Instant;
import java.util.UUID;

/** Сессия в списке пользователя. */
@Value
@Builder
@Jacksonized
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class SessionResponseDto  {
    UUID id;
    String taskId;
    String title;

    @Schema(description = "Текущий этап задачи")
    String stage;

    @Schema(description = "Состояние этапа: ACTIVE, AWAITING_CONFIRMATION, EXECUTING, FINISHED")
    String stageState;

    Instant createdAt;

    @Schema(description = "Сессия занята обработкой сообщения")
    boolean busy;
}
