package ru.sbrf.cpri.agent.client.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
/** Тело запроса записи ответа шага. */
@Data
@NoArgsConstructor
@AllArgsConstructor

public class InspectionAnswerUpdateRequestDto {
    private String answer;
}
