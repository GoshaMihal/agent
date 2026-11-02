package ru.sbrf.cpri.agent.task.declarative;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ru.sbrf.cpri.agent.exceptions.ActionRejectedException;
import ru.sbrf.cpri.agent.task.spi.ActionContext;
import ru.sbrf.cpri.agent.task.spi.ActionRequest;
import ru.sbrf.cpri.agent.task.spi.OkStepOutcome;
import ru.sbrf.cpri.agent.task.spi.StageSpec;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepFunction;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/**
 * Один запрос действия этапа. Отдельный шаг на запрос: повтор после сбоя повторяет только его, а ответы выполненных запросов
 * остаются результатами шагов и попадают в следующие запросы и в шаблон результата. Отказ основного сервиса по бизнес-причине
 * не повторяется, а переключает на ветвь.
 */
final class ActionRequestStep implements StepFunction {

    private final SpecIndex index;
    private final StageSpec stage;
    private final ActionRequest request;
    private final List<String> earlierRequests;

    ActionRequestStep(SpecIndex index, StageSpec stage, ActionRequest request, List<String> earlierRequests) {
        this.index = index;
        this.stage = stage;
        this.request = request;
        this.earlierRequests = List.copyOf(earlierRequests);
    }

    @Override
    public String name() {
        return DeclarativeSteps.requestStep(stage.getId(), request.getName());
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        Map<String, Map<String, Object>> results = new LinkedHashMap<>();
        for (String earlier : earlierRequests) {
            results.put(earlier, ctx.getResults().find(DeclarativeSteps.requestStep(stage.getId(), earlier), -1)
                    .filter(OkStepOutcome.class::isInstance).map(o -> ((OkStepOutcome) o).getData()).orElse(Map.of()));
        }
        ActionContext action = new ActionContext(FieldStates.collected(index, ctx.getState()), results, ctx.getUserId(), ctx.getIdempotencyKey(), ctx.getAttempt());
        try {
            Map<String, Object> response = request.getCall().execute(action);
            return StepOutcome.ok(response == null ? Map.of() : response);
        } catch (ActionRejectedException e) {
            return StepOutcome.negative(DeclarativeSteps.REQUEST_REJECTED, Map.of("request", request.getName(), "reason", String.valueOf(e.getMessage())));
        }
    }
}
