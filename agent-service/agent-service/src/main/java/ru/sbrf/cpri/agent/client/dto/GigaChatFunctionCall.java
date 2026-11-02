package ru.sbrf.cpri.agent.client.dto;

import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
/** Вызов функции, который вернула модель. */
@Data
@NoArgsConstructor
@AllArgsConstructor

public class GigaChatFunctionCall {
    private String name;
    private Map<String, Object> arguments;
}
