package ru.sbrf.cpri.agent.service.client;

import java.util.List;
import ru.sbrf.cpri.agent.client.dto.InspectionAnswerDto;
import ru.sbrf.cpri.agent.client.dto.InspectionGroupDto;
import ru.sbrf.cpri.agent.client.dto.InspectionStepDto;
import ru.sbrf.cpri.agent.client.dto.InspectionSummaryDto;

/** Обёртка над клиентом inspections-service: ключ идемпотентности записи и единый перевод сбоев в StepFailedException. */
public interface InspectionsClientService {

    List<InspectionSummaryDto> inspections();

    List<InspectionGroupDto> groups(String scenarioId);

    List<InspectionStepDto> steps(String scenarioId, String groupId);

    List<InspectionAnswerDto> answers(String inspectionId);

    /** Записывает ответ шага; повтор с тем же ключом безопасен, потому что PUT перезаписывает значение. */
    InspectionAnswerDto putAnswer(String inspectionId, String stepId, String value, String idempotencyKey);
}
