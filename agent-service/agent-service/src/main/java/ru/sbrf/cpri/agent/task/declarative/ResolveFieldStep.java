package ru.sbrf.cpri.agent.task.declarative;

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
 * Шаг цикла по названным значениям: проверяет одно значение. Если поля, от которых оно зависит, ещё пусты, значение ждёт
 * (данные этапа, {@code _pending}). Иначе значение сохраняется за своим этапом или шаг возвращает негативный исход:
 * {@code value_not_found} (нет среди вариантов) и {@code value_unfit} (не число).
 */
final class ResolveFieldStep implements StepFunction {

    private final SpecIndex index;
    private final FieldResolver resolver;

    ResolveFieldStep(SpecIndex index, FieldResolver resolver) {
        this.index = index;
        this.resolver = resolver;
    }

    @Override
    public String name() {
        return DeclarativeSteps.RESOLVE_FIELD;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        String fieldName = String.valueOf(ctx.getItem().get("field"));
        String raw = String.valueOf(ctx.getItem().get("raw"));
        FieldDefinition field = index.field(fieldName);
        StageSpec owner = index.stageOf(fieldName);
        CollectedValues values = FieldStates.collected(index, ctx.getState());
        Map<String, String> pending = FieldStates.pending(ctx.getState(), owner.getId());
        if (!FieldStates.dependenciesKnown(field, values)) {
            return defer(field, owner, raw, values, pending);
        }
        Resolution resolution = resolver.resolve(field, raw, values);
        Map<String, Object> payload = Map.of("stage", owner.getId(), "field", fieldName, "raw", raw);
        return switch (resolution.getStatus()) {
            case RESOLVED -> {
                Map<String, Object> patch = FieldStates.write(index, values, field, resolution.getValue());
                if (pending.remove(fieldName) != null) {
                    patch.putAll(FieldStates.pendingPatch(owner.getId(), pending));
                }
                boolean early = !owner.getId().equals(ctx.getStageId());
                yield StepOutcome.ok(MessageOutcomes.recordedData(field, owner.getId(), resolution.getValue().getLabel(), early), patch);
            }
            case NOT_FOUND -> {
                Map<String, Object> negative = new LinkedHashMap<>(payload);
                negative.put("options", FieldPrompt.toData(resolution.getOptions()));
                yield StepOutcome.negative(DeclarativeSteps.VALUE_NOT_FOUND, negative);
            }
            case UNFIT -> StepOutcome.negative(DeclarativeSteps.VALUE_UNFIT, payload);
        };
    }

    private StepOutcome defer(FieldDefinition field, StageSpec owner, String raw, CollectedValues values, Map<String, String> pending) {
        pending.put(field.getName(), raw);
        List<String> waiting = field.getDependsOn().stream().filter(d -> !values.has(d)).toList();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("deferred", true);
        data.put("stage", owner.getId());
        data.put("field", field.getName());
        data.put("raw", raw);
        data.put("waiting", waiting);
        return StepOutcome.ok(data, FieldStates.pendingPatch(owner.getId(), pending));
    }
}
