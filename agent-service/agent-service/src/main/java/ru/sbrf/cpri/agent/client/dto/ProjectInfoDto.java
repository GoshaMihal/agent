package ru.sbrf.cpri.agent.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Упрощённый проект: id и только запрошенные ключи. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProjectInfoDto {
    private String id;
    private List<ProjectInfoKeyDto> projectInfo;
}
