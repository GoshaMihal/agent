package ru.sbrf.cpri.agent.task.inspection.steps;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.inspection.InspectionStep;
import ru.sbrf.cpri.agent.task.inspection.InspectionSteps;
import ru.sbrf.cpri.agent.task.inspection.llm.ValueMatcher;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionState;
import ru.sbrf.cpri.agent.task.inspection.model.Part;
import ru.sbrf.cpri.agent.task.inspection.model.Step;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/** Значение в формате найденного шага: вариант, число, текст или дата. Не подошло — негативный исход, ветвь уточнит. */
@Component
@RequiredArgsConstructor
public class ResolveValueStep implements InspectionStep {

    private final ValueMatcher valueMatcher;

    @Override
    public String name() {
        return InspectionSteps.RESOLVE_VALUE;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        Map<String, Object> resolved = ctx.getResults().data(InspectionSteps.RESOLVE_STEP, ctx.getItemIndex());
        String stepId = String.valueOf(resolved.get("stepId"));
        Step step = new InspectionState(ctx.getState()).catalog().step(stepId);
        Part part = Part.fromPayload(ctx.getItem());
        String value = resolved.get("value") instanceof String matched ? matched : valueMatcher.match(part.getValue(), List.of(step)).get(stepId);
        if (value == null || !step.accepts(value)) {
            return StepOutcome.negative(InspectionSteps.VALUE_UNFIT, Map.of("stepId", stepId));
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("stepId", stepId);
        data.put("value", value);
        return StepOutcome.ok(data);
    }
}
