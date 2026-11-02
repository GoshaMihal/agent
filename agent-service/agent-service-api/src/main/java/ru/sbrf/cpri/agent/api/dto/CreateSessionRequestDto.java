package ru.sbrf.cpri.agent.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;
import jakarta.validation.constraints.NotBlank;

/** Тело POST /sessions: свободный текст, по которому определяется задача. */
@Value
@Builder
@Jacksonized
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class CreateSessionRequestDto  {
    @NotBlank
    @Schema(description = "Свободный текст пользователя", example = "Начинаю обследование Крыльцо", requiredMode = Schema.RequiredMode.REQUIRED)
    String text;
}
