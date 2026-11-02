package ru.sbrf.cpri.agent.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Сколько проектов в срок и просрочено; процент есть не у всех блоков сводки. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class StatusCountsDto {
    private Integer onTime;
    private Integer overdue;
    private Integer percent;
}
