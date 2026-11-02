package ru.sbrf.cpri.agent.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;


/** Шаг обработки сообщения и прогресс цикла. */
@Value
@Builder
@Jacksonized
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class StepDto  {
    @Schema(description = "Имя шага", example = "resolve_step")
    String name;

    @Schema(description = "PENDING, RUNNING, DONE, SKIPPED, AWAITING_CLARIFICATION, FAILED")
    String status;

    Integer attempt;

    @Schema(description = "Номер элемента цикла (с единицы)")
    Integer item;

    @Schema(description = "Всего элементов в цикле")
    Integer of;
}
