package ru.sbrf.cpri.agent.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Ключ проекта в ответе упрощённых проектов: значения — просто тексты. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProjectInfoKeyDto {
    private String label;
    private String name;
    private List<String> values;
}
