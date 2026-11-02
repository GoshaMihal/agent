package ru.sbrf.cpri.agent.engine.impl;

import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.domain.model.PendingQuestion;
import ru.sbrf.cpri.agent.engine.ClarificationStep;
import ru.sbrf.cpri.agent.enums.ClarificationAction;
import ru.sbrf.cpri.agent.task.TaskRegistry;
import ru.sbrf.cpri.agent.task.spi.ClarificationHandler;
import ru.sbrf.cpri.agent.task.spi.ClarificationResult;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;
import ru.sbrf.cpri.agent.task.spi.TaskDefinition;

/**
 * Шаг resolve_clarification: разбирает ответ на уточнение. Три исхода: ответ, прямое указание пропустить, всё остальное.
 * Как именно распознать ответ, решает {@link ClarificationHandler} задачи.
 */
@Component
@RequiredArgsConstructor
public class ClarificationStepImpl implements ClarificationStep {

    private final TaskRegistry registry;

    @Override
    public String name() {
        return RESOLVE_CLARIFICATION;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        TaskDefinition task = registry.require(ctx.getTaskId());
        ClarificationHandler handler = task.clarification();
        PendingQuestion question = ctx.getState().pendingQuestion()
                .orElseThrow(() -> new IllegalStateException("Нет вопроса, на который ждём ответ"));
        if (handler == null) {
            throw new IllegalStateException("У задачи " + task.id() + " нет разбора уточнений");
        }
        ClarificationResult result = handler.resolve(ctx, question, ctx.getText());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("action", result.getAction().name());
        data.put("itemPayloadPatch", result.getItemPayloadPatch());
        data.put("contextPatch", result.getContextPatch());
        if (result.getAction() == ClarificationAction.UNRECOGNIZED) {
            PendingQuestion updated = question.withContext(merge(question.getContext(), result.getContextPatch()));
            data.put("reply", handler.reaskText(ctx, updated, question.getAttempts() + 1));
        }
        return StepOutcome.ok(data, result.getStatePatch());
    }

    private static Map<String, Object> merge(Map<String, Object> context, Map<String, Object> patch) {
        Map<String, Object> merged = new LinkedHashMap<>(context);
        merged.putAll(patch);
        return merged;
    }
}
