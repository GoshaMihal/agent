package ru.sbrf.cpri.agent.task.declarative;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ru.sbrf.cpri.agent.task.spi.CollectedValues;
import ru.sbrf.cpri.agent.task.spi.FieldDefinition;
import ru.sbrf.cpri.agent.task.spi.StageSpec;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepFunction;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/**
 * Шаг settle_pending: проверяет значения, которые ждали зависимых полей (в том числе полей будущих этапов, названных заранее),
 * как только эти поля стали известны. Подошедшее значение сохраняется; не подошедшее отбрасывается с замечанием в ответе,
 * потому что сообщение уже не в цикле и спросить, какой вариант имелся в виду, поле запросят в обычном порядке.
 */
final class SettlePendingStep implements StepFunction {

    private final SpecIndex index;
    private final FieldResolver resolver;
    private final DeclarativeTexts texts;

    SettlePendingStep(SpecIndex index, FieldResolver resolver, DeclarativeTexts texts) {
        this.index = index;
        this.resolver = resolver;
        this.texts = texts;
    }

    @Override
    public String name() {
        return DeclarativeSteps.SETTLE_PENDING;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        CollectedValues values = FieldStates.collected(index, ctx.getState());
        Map<String, Object> patch = new LinkedHashMap<>();
        List<Map<String, Object>> recorded = new ArrayList<>();
        List<String> notices = new ArrayList<>();
        for (StageSpec stage : index.stages()) {
            Map<String, String> pending = FieldStates.pending(ctx.getState(), stage.getId());
            if (pending.isEmpty()) {
                continue;
            }
            Map<String, String> left = new LinkedHashMap<>(pending);
            for (FieldDefinition field : index.dependencyOrder(pending.keySet().stream().map(index::field).toList())) {
                if (!FieldStates.dependenciesKnown(field, values)) {
                    continue;
                }
                String raw = left.remove(field.getName());
                Resolution resolution = resolver.resolve(field, raw, values);
                if (resolution.isResolved()) {
                    patch.putAll(FieldStates.write(index, values, field, resolution.getValue()));
                    values = values.with(field.getName(), resolution.getValue());
                    recorded.add(MessageOutcomes.recordedData(field, stage.getId(), resolution.getValue().getLabel(), !stage.getId().equals(ctx.getStageId())));
                } else {
                    notices.add(texts.pendingRejected(field, raw));
                }
            }
            if (left.size() != pending.size()) {
                patch.putAll(FieldStates.pendingPatch(stage.getId(), left));
            }
        }
        if (recorded.isEmpty() && notices.isEmpty() && patch.isEmpty()) {
            return StepOutcome.ok();
        }
        return StepOutcome.ok(Map.of("recorded", recorded, "notices", notices), patch);
    }
}
