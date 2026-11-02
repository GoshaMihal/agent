package ru.sbrf.cpri.agent.client.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Тело запроса сводки: по каким проектам считать. Без списка (null) считаются все подходящие. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AggregationRequestDto {
    private List<String> idList;
}
