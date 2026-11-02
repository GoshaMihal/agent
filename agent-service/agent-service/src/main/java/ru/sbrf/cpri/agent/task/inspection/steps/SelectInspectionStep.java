package ru.sbrf.cpri.agent.task.inspection.steps;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.inspection.InspectionStep;
import ru.sbrf.cpri.agent.task.inspection.InspectionSteps;
import ru.sbrf.cpri.agent.task.inspection.llm.InspectionMatcher;
import ru.sbrf.cpri.agent.client.dto.InspectionSummaryDto;
import ru.sbrf.cpri.agent.service.client.InspectionsClientService;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/** Этап 1: какое обследование назвал пользователь. Поле inspection: список из GET /inspections и подбор моделью. */
@Component
@RequiredArgsConstructor
public class SelectInspectionStep implements InspectionStep {

    private final InspectionsClientService client;
    private final InspectionMatcher matcher;

    @Override
    public String name() {
        return InspectionSteps.SELECT_INSPECTION;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        List<InspectionSummaryDto> inspections = client.inspections();
        if (inspections.isEmpty()) {
            return StepOutcome.negative(InspectionSteps.NO_INSPECTIONS);
        }
        Optional<InspectionSummaryDto> match = matcher.match(ctx.getText(), inspections);
        if (match.isEmpty()) {
            return StepOutcome.negative(InspectionSteps.INSPECTION_NOT_FOUND,
                    Map.of("names", inspections.stream().map(InspectionSummaryDto::getName).toList()));
        }
        InspectionSummaryDto inspection = match.get();
        return StepOutcome.ok(Map.of(), Map.of("inspectionId", inspection.getId(), "inspectionName", inspection.getName(),
                "scenarioId", inspection.getScenarioId()));
    }
}
