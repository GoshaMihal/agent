package ru.sbrf.cpri.agent.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
/** Шаг сценария: property хранит тип ответа, единицу измерения и варианты. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class InspectionStepDto {
    private String id;
    private String question;
    private Integer step;
    private Map<String, String> property;
}
