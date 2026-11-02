package ru.sbrf.cpri.agent.client.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
/** Вариант ответа модели. */
@Data
@NoArgsConstructor
@AllArgsConstructor

public class GigaChatChoice {
    private GigaChatMessage message;

    @JsonProperty("finish_reason")
    private String finishReason;
}
