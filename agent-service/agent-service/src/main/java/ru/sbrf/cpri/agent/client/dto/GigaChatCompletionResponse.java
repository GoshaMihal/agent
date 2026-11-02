package ru.sbrf.cpri.agent.client.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
/** Ответ chat/completions. */
@Data
@NoArgsConstructor
@AllArgsConstructor

public class GigaChatCompletionResponse {
    private List<GigaChatChoice> choices;
}
