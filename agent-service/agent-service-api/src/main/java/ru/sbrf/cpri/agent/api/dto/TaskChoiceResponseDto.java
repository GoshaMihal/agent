package ru.sbrf.cpri.agent.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;
import java.util.List;

/** Задача не определена: уточняющий вопрос со списком задач, сессия не создаётся. */
@Value
@Builder
@Jacksonized
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class TaskChoiceResponseDto implements CreateSessionResultDto {
    @Schema(description = "Уточняющий вопрос")
    String reply;

    @Schema(description = "Доступные задачи")
    List<TaskResponseDto> tasks;
}
