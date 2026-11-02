package ru.sbrf.cpri.agent.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Ключ проектов из project-service: name — технический, label — подпись для пользователя, values — справочник (у текстовых ключей пуст). */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProjectKeyDto {
    private String id;
    private String name;
    private String label;
    private List<ProjectKeyValueDto> values;
}
