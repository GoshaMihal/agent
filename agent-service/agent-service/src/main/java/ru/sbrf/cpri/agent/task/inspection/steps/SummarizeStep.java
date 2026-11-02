package ru.sbrf.cpri.agent.task.inspection.steps;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.inspection.InspectionStep;
import ru.sbrf.cpri.agent.task.inspection.InspectionSteps;
import ru.sbrf.cpri.agent.task.inspection.InspectionTexts;
import ru.sbrf.cpri.agent.task.inspection.model.Catalog;
import ru.sbrf.cpri.agent.task.inspection.model.Group;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionState;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionBatch;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/**
 * Итог пакета: записано, пропущено, заметки, незаполненное в тронутых группах. Заодно находит группы, заполненные целиком, о
 * которых ещё не спрашивали: по ним {@code nextTransition} решит, просить ли подтверждение завершения.
 */
@Component
@RequiredArgsConstructor
public class SummarizeStep implements InspectionStep {

    private final InspectionTexts texts;

    @Override
    public String name() {
        return InspectionSteps.SUMMARIZE;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        InspectionState state = new InspectionState(ctx.getState());
        Catalog catalog = state.catalog();
        Map<String, String> filled = state.filled();
        InspectionBatch batch = state.batch();
        List<String> announced = state.announced();
        List<String> completedNames = new ArrayList<>();
        batch.getSaved().keySet().stream().map(id -> catalog.step(id).getGroupId()).distinct().forEach(groupId -> {
            Group group = catalog.group(groupId);
            if (Catalog.isComplete(group, filled.keySet()) && !announced.contains(groupId)) {
                announced.add(groupId);
                completedNames.add(group.getName());
            }
        });
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("announced", announced);
        patch.put("batch", batch.withCompleted(completedNames).toState());
        return StepOutcome.ok(Map.of("reply", texts.summary(batch, catalog, filled)), patch);
    }
}
