package ru.sbrf.cpri.agent.task.declarative;

import java.util.LinkedHashMap;
import java.util.Map;
import ru.sbrf.cpri.agent.task.spi.ActionDefinition;
import ru.sbrf.cpri.agent.task.spi.CollectedValues;
import ru.sbrf.cpri.agent.task.spi.StageSpec;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepFunction;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;
import ru.sbrf.cpri.agent.util.Templates;

/**
 * Шаг compose_result: сообщение о результате действия этапа по шаблону. {@code {поле}} — подпись значения, {@code {запрос.ключ}} —
 * значение из ответа запроса. Перед результатом идёт то, что сообщение записало до завершения.
 */
final class ComposeResultStep implements StepFunction {

    private final SpecIndex index;

    ComposeResultStep(SpecIndex index) {
        this.index = index;
    }

    @Override
    public String name() {
        return DeclarativeSteps.COMPOSE_RESULT;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        StageSpec stage = index.stage(ctx.getStageId());
        ActionDefinition action = stage.getAction();
        CollectedValues values = FieldStates.collected(index, ctx.getState());
        String result = Templates.render(action.getResultTemplate(), name -> lookup(ctx, stage, values, name));
        String before = String.valueOf(ctx.getResults().data(DeclarativeSteps.FIELD_REPLY, -1).getOrDefault("reply", ""));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("reply", before.isBlank() ? result : before + "\n" + result);
        return StepOutcome.ok(data);
    }

    private static String lookup(StepContext ctx, StageSpec stage, CollectedValues values, String name) {
        int dot = name.indexOf('.');
        if (dot < 0) {
            return values.label(name);
        }
        Object value = ctx.getResults().data(DeclarativeSteps.requestStep(stage.getId(), name.substring(0, dot)), -1).get(name.substring(dot + 1));
        return value == null ? null : value.toString();
    }
}
