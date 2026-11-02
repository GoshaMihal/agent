package ru.sbrf.cpri.agent.task.declarative;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ru.sbrf.cpri.agent.domain.model.LlmCall;
import ru.sbrf.cpri.agent.enums.FieldType;
import ru.sbrf.cpri.agent.service.client.LlmGateway;
import ru.sbrf.cpri.agent.task.spi.CollectedValues;
import ru.sbrf.cpri.agent.task.spi.FieldDefinition;
import ru.sbrf.cpri.agent.task.spi.LoopItem;
import ru.sbrf.cpri.agent.task.spi.StageSpec;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepFunction;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;
import ru.sbrf.cpri.agent.util.Args;
import ru.sbrf.cpri.agent.util.Schemas;

/**
 * Шаг extract_fields: достаёт из сообщения значения полей. Схема функции включает поля текущего этапа и поля следующих
 * этапов, помеченные {@code acceptEarly}; остальные поля будущих этапов не извлекаются, их запросят, когда этап наступит.
 * Каждое названное значение становится элементом цикла в порядке зависимостей полей (сначала дом, затем квартира).
 */
final class ExtractFieldsStep implements StepFunction {

    static final String FUNCTION = "extract_fields";

    private final SpecIndex index;
    private final LlmGateway llm;

    ExtractFieldsStep(SpecIndex index, LlmGateway llm) {
        this.index = index;
        this.llm = llm;
    }

    @Override
    public String name() {
        return DeclarativeSteps.EXTRACT_FIELDS;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        StageSpec current = index.stage(ctx.getStageId());
        List<FieldDefinition> accepted = index.accepted(current.getId());
        if (accepted.isEmpty()) {
            return StepOutcome.ok(Map.of("count", 0));
        }
        CollectedValues values = FieldStates.collected(index, ctx.getState());
        Map<String, Object> properties = new LinkedHashMap<>();
        for (FieldDefinition field : accepted) {
            properties.put(field.getName(), field.getType() == FieldType.NUMBER ? Schemas.number(field.getDescription()) : Schemas.string(field.getDescription()));
        }
        Map<String, Object> args = llm.call(LlmCall.of(prompt(current, accepted, values), ctx.getText(),
                Schemas.function(FUNCTION, "Достаёт из сообщения значения полей", properties)));
        List<LoopItem> items = new ArrayList<>();
        for (FieldDefinition field : index.dependencyOrder(accepted)) {
            String raw = Args.text(args, field.getName());
            if (raw != null) {
                items.add(new LoopItem(DeclarativeSteps.KIND_FIELD, Map.of("stage", index.stageOf(field.getName()).getId(), "field", field.getName(), "raw", raw)));
            }
        }
        if (items.isEmpty()) {
            return StepOutcome.ok(Map.of("count", 0));
        }
        return StepOutcome.split(items, Map.of("count", items.size()), Map.of());
    }

    private String prompt(StageSpec current, List<FieldDefinition> accepted, CollectedValues values) {
        StringBuilder sb = new StringBuilder("Ты достаёшь из сообщения пользователя значения полей задачи «").append(index.spec().getTitle())
                .append("». Сейчас этап «").append(DeclarativeTexts.titleOf(current)).append("».\nПоля:\n");
        for (FieldDefinition field : accepted) {
            StageSpec owner = index.stageOf(field.getName());
            sb.append("- ").append(field.getName()).append(" — ").append(field.getDescription());
            if (!owner.getId().equals(current.getId())) {
                sb.append(" (поле этапа «").append(DeclarativeTexts.titleOf(owner)).append("», его можно назвать заранее)");
            }
            sb.append(";\n");
        }
        if (!values.names().isEmpty()) {
            sb.append("Уже введено (пользователь может это изменить):\n");
            values.getValues().forEach((name, value) -> sb.append("- ").append(name).append(": ").append(value.getLabel()).append('\n'));
        }
        return sb.append("Верни только те поля, значение которых пользователь назвал в сообщении, словами пользователя. "
                + "Если значения нет — не включай поле. Ничего не выдумывай.").toString();
    }
}
