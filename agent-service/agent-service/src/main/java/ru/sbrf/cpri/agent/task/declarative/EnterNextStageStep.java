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
 * Последний шаг выполнения этапа, за которым идёт другой этап: сообщает, что нового этапа ждёт пользователь. То, что уже
 * введено заранее ({@code acceptEarly}), перечисляется и не запрашивается, а просьба относится к первому ещё пустому
 * обязательному полю нового этапа.
 */
final class EnterNextStageStep implements StepFunction {

    private final SpecIndex index;
    private final DeclarativeTexts texts;

    EnterNextStageStep(SpecIndex index, DeclarativeTexts texts) {
        this.index = index;
        this.texts = texts;
    }

    @Override
    public String name() {
        return DeclarativeSteps.ENTER_NEXT_STAGE;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        StageSpec current = index.stage(ctx.getStageId());
        StageSpec next = index.next(current.getId()).orElseThrow(() -> new IllegalStateException("После этапа " + current.getId() + " нет следующего"));
        CollectedValues values = FieldStates.collected(index, ctx.getState());
        List<String> parts = new ArrayList<>();
        Object composed = ctx.getResults().data(DeclarativeSteps.COMPOSE_RESULT, -1).get("reply");
        if (composed != null) {
            parts.add(composed.toString());
        } else {
            Object recorded = ctx.getResults().data(DeclarativeSteps.FIELD_REPLY, -1).get("reply");
            if (recorded != null) {
                parts.add(recorded.toString());
            }
            parts.add(texts.stageDone(current));
        }
        parts.add(texts.nextStage(next));
        if (next.getFields().stream().anyMatch(f -> values.has(f.getName()))) {
            parts.add(texts.alreadyKnown(next, values));
        }
        Map<String, Object> data = new LinkedHashMap<>();
        List<FieldDefinition> missing = FieldStates.missing(index, next, values);
        if (missing.isEmpty()) {
            parts.add(texts.nextStageReady(next));
        } else {
            FieldPrompt prompt = FieldPrompt.of(texts, missing.get(0), values);
            parts.add(prompt.getText());
            data.put("options", prompt.optionData());
        }
        data.put("reply", String.join(" ", parts));
        return StepOutcome.ok(data);
    }
}
