package ru.sbrf.cpri.agent.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** ГОСБ в сводке project-service. Список id проектов ГОСБ отчёту не нужен и не читается. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class AggregationGosbDto {
    private String gosb;
    private String name;
    private Integer plan;
    private Integer planReportDate;
    private StatusCountsDto projectStatusDone;
    private StatusCountsDto projectStatusInProgress;
    private StatusCountsDto projectPredict;
}
