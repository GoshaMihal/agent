package ru.sbrf.cpri.agent.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;
import java.util.UUID;

/** Сессия создана: задача определена, первое сообщение поставлено в очередь. */
@Value
@Builder
@Jacksonized
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class CreateSessionResponseDto implements CreateSessionResultDto {
    @Schema(description = "Идентификатор сессии")
    UUID sessionId;

    @Schema(description = "Определённая задача")
    TaskResponseDto task;

    @Schema(description = "Идентификатор первого сообщения; по нему опрашивается статус")
    UUID messageId;
}
