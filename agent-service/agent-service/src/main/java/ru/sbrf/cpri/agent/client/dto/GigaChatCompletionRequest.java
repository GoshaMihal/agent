package ru.sbrf.cpri.agent.client.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.Builder;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
/** Запрос chat/completions. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class GigaChatCompletionRequest {
    private String model;
    private List<GigaChatMessage> messages;
    private List<GigaChatFunctionDef> functions;

    @JsonProperty("function_call")
    private Object functionCall;

    private Double temperature;
}
