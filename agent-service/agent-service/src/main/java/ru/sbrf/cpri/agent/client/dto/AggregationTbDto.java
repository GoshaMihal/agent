package ru.sbrf.cpri.agent.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** ТБ в сводке project-service: цифры — суммы по его ГОСБ. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class AggregationTbDto {
    private String tb;
    private String name;
    private Integer plan;
    private Integer planReportDate;
    private StatusCountsDto projectStatusDone;
    private StatusCountsDto projectStatusInProgress;
    private StatusCountsDto projectPredict;
    private List<AggregationGosbDto> gosbList;
}
