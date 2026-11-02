package ru.sbrf.cpri.agent.task.inspection.steps;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.inspection.CatalogLoader;
import ru.sbrf.cpri.agent.task.inspection.InspectionStep;
import ru.sbrf.cpri.agent.task.inspection.InspectionSteps;
import ru.sbrf.cpri.agent.task.inspection.InspectionTexts;
import ru.sbrf.cpri.agent.task.inspection.model.Catalog;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionState;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionBatch;
import ru.sbrf.cpri.agent.client.dto.InspectionAnswerDto;
import ru.sbrf.cpri.agent.service.client.InspectionsClientService;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/** Выполнение этапа 1: каталог шагов и уже заполненные ответы обследования; «заполнено k из N». Только чтение. */
@Component
@RequiredArgsConstructor
public class LoadCatalogStep implements InspectionStep {

    private final CatalogLoader loader;
    private final InspectionsClientService client;
    private final InspectionTexts texts;

    @Override
    public String name() {
        return InspectionSteps.LOAD_CATALOG;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        InspectionState state = new InspectionState(ctx.getState());
        Catalog catalog = loader.load(ctx.getState().string(InspectionState.SELECT, "scenarioId"));
        Map<String, String> filled = new LinkedHashMap<>();
        List<InspectionAnswerDto> answers = client.answers(state.inspectionId());
        answers.stream().filter(a -> catalog.step(a.getStepId()) != null && a.getAnswer() != null && !a.getAnswer().isBlank())
                .forEach(a -> filled.put(a.getStepId(), a.getAnswer()));
        String name = state.inspectionName();
        String reply = filled.isEmpty() ? texts.started(name, 0, catalog.size()) : texts.resumed(name, filled.size(), catalog.size());
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("catalog", catalog.toState());
        patch.put(InspectionState.FILL + "/filled", filled);
        patch.put(InspectionState.FILL + "/savedAll", new LinkedHashMap<String, String>());
        patch.put(InspectionState.FILL + "/announced", List.of());
        patch.put(InspectionState.FILL + "/batch", InspectionBatch.empty());
        return StepOutcome.ok(Map.of("reply", reply), patch);
    }
}
