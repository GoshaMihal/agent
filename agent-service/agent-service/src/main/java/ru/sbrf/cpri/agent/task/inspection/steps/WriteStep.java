package ru.sbrf.cpri.agent.task.inspection.steps;

import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.inspection.InspectionStep;
import ru.sbrf.cpri.agent.task.inspection.InspectionSteps;
import ru.sbrf.cpri.agent.task.inspection.InspectionTexts;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionState;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionBatch;
import ru.sbrf.cpri.agent.task.inspection.model.Part;
import ru.sbrf.cpri.agent.task.inspection.model.Step;
import ru.sbrf.cpri.agent.service.client.InspectionsClientService;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/**
 * Запись ответа: PUT в inspections-service. Заполненный шаг меняется только по явной просьбе. Запись идемпотентна (PUT
 * перезаписывает значение), ключ идемпотентности уходит в заголовке. Сбой запроса — технический: шаг повторится.
 */
@Component
@RequiredArgsConstructor
public class WriteStep implements InspectionStep {

    private final InspectionsClientService client;
    private final InspectionTexts texts;

    @Override
    public String name() {
        return InspectionSteps.WRITE;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        InspectionState state = new InspectionState(ctx.getState());
        Map<String, Object> resolved = ctx.getResults().data(InspectionSteps.RESOLVE_VALUE, ctx.getItemIndex());
        Step step = state.catalog().step(String.valueOf(resolved.get("stepId")));
        String value = String.valueOf(resolved.get("value"));
        Part part = Part.fromPayload(ctx.getItem());
        Map<String, String> filled = state.filled();
        String existing = filled.get(step.getId());
        InspectionBatch batch = state.batch();
        if (existing != null && !existing.equals(value) && !part.isChangeExisting()) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("written", false);
            return StepOutcome.ok(data, Map.of("batch", batch.withNotice(texts.alreadyFilled(step, existing)).toState()));
        }
        if (!value.equals(existing)) {
            client.putAnswer(state.inspectionId(), step.getId(), value, ctx.getIdempotencyKey());
        }
        filled.put(step.getId(), value);
        Map<String, String> savedAll = state.savedAll();
        savedAll.put(step.getId(), value);
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("filled", filled);
        patch.put("savedAll", savedAll);
        patch.put("batch", batch.withSaved(step.getId(), value).toState());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("written", true);
        data.put("stepId", step.getId());
        data.put("value", value);
        return StepOutcome.ok(data, patch);
    }
}
