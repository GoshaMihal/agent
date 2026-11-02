package ru.sbrf.cpri.agent.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;
import java.util.List;
import java.util.Map;

/** Итог обработанного сообщения. */
@Value
@Builder
@Jacksonized
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class MessageResultDto  {
    @Schema(description = "Ответ агента")
    String reply;

    @Schema(description = "Варианты ответа, если агент ждёт выбора")
    List<OptionDto> options;

    @Schema(description = "Задача завершена")
    boolean finished;

    @Schema(description = "Состояние этапа после сообщения")
    String stage;

    @Schema(description = "Вопрос агента, на который ждём ответ")
    String pendingQuestion;

    @Schema(description = "Дополнительные поля ответа для клиента: их кладёт задача (например, id проектов отчёта). Нет поля, если задача ничего не добавила")
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    Map<String, Object> payload;
}
