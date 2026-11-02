package ru.sbrf.cpri.agent.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;
import java.util.List;
import java.util.UUID;

/** Статус сообщения для polling. */
@Value
@Builder
@Jacksonized
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class GetMessageStatusResponseDto  {
    UUID messageId;
    UUID sessionId;

    @Schema(description = "QUEUED, RUNNING, DONE, FAILED")
    String status;

    List<StepDto> steps;
    MessageResultDto result;
    ErrorDto error;
}
