package ru.sbrf.cpri.agent.client.dto;

import lombok.Builder;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
/** Описание функции для принудительного вызова. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GigaChatFunctionDef {
    private String name;
    private String description;
    private Object parameters;
}
