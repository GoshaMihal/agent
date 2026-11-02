package ru.sbrf.cpri.agent.client.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Тело запроса упрощённых проектов: имена ключей, значения которых нужны. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProjectInfoRequestDto {
    private List<String> keys;
}
