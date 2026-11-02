package ru.sbrf.cpri.agent.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;
import jakarta.validation.constraints.NotBlank;

/** Тело POST /sessions/{id}/messages. */
@Value
@Builder
@Jacksonized
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class SendMessageRequestDto  {
    @NotBlank
    @Schema(description = "Текст сообщения пользователя", requiredMode = Schema.RequiredMode.REQUIRED)
    String text;
}
