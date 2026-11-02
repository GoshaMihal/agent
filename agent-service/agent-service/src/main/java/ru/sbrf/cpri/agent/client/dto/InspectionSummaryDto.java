package ru.sbrf.cpri.agent.client.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
/** Обследование в списке inspections-service. */
@Data
@NoArgsConstructor
@AllArgsConstructor

public class InspectionSummaryDto {
    private String id;
    private String name;
    private String createdAt;
    private String nameScenario;
    private String scenarioId;
}
