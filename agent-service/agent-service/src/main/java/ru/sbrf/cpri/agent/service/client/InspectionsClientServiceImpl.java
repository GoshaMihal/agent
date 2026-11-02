package ru.sbrf.cpri.agent.service.client;

import java.util.List;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.sbrf.cpri.agent.client.InspectionsClient;
import ru.sbrf.cpri.agent.client.dto.InspectionAnswerDto;
import ru.sbrf.cpri.agent.client.dto.InspectionAnswerUpdateRequestDto;
import ru.sbrf.cpri.agent.client.dto.InspectionGroupDto;
import ru.sbrf.cpri.agent.client.dto.InspectionStepDto;
import ru.sbrf.cpri.agent.client.dto.InspectionSummaryDto;
import ru.sbrf.cpri.agent.exceptions.StepFailedException;

@Service
@RequiredArgsConstructor
public class InspectionsClientServiceImpl implements InspectionsClientService {

    private final InspectionsClient client;

    @Override
    public List<InspectionSummaryDto> inspections() {
        return call("список обследований", client::getInspections);
    }

    @Override
    public List<InspectionGroupDto> groups(String scenarioId) {
        return call("группы сценария", () -> client.getGroups(scenarioId));
    }

    @Override
    public List<InspectionStepDto> steps(String scenarioId, String groupId) {
        return call("шаги группы", () -> client.getSteps(scenarioId, groupId));
    }

    @Override
    public List<InspectionAnswerDto> answers(String inspectionId) {
        return call("ответы обследования", () -> client.getAnswers(inspectionId));
    }

    @Override
    public InspectionAnswerDto putAnswer(String inspectionId, String stepId, String value, String idempotencyKey) {
        return call("запись ответа", () -> client.putStepAnswer(inspectionId, stepId, idempotencyKey,
                new InspectionAnswerUpdateRequestDto(value)));
    }

    private static <T> T call(String what, Supplier<T> request) {
        try {
            return request.get();
        } catch (RuntimeException e) {
            throw new StepFailedException("inspections-service: " + what + ": " + e.getMessage(), e);
        }
    }
}
