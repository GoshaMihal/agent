package ru.sbrf.cpri.agent.engine.impl;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.domain.model.LlmCall;
import ru.sbrf.cpri.agent.engine.IntentDetector;
import ru.sbrf.cpri.agent.enums.Intent;
import ru.sbrf.cpri.agent.enums.Scope;
import ru.sbrf.cpri.agent.enums.StageState;
import ru.sbrf.cpri.agent.service.client.LlmGateway;
import ru.sbrf.cpri.agent.task.TaskRegistry;
import ru.sbrf.cpri.agent.task.spi.QuestionDefinition;
import ru.sbrf.cpri.agent.task.spi.StageDefinition;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;
import ru.sbrf.cpri.agent.task.spi.TaskDefinition;
import ru.sbrf.cpri.agent.util.Args;
import ru.sbrf.cpri.agent.util.Schemas;

/**
 * Первый шаг любого сообщения: форсированная функция detect_intent. Модель только распознаёт намерение, а решение о
 * завершении принимает код этапа. Если по состоянию возможно единственное намерение, модель не вызывается.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IntentDetectorImpl implements IntentDetector {

    private final TaskRegistry registry;
    private final LlmGateway llm;

    @Override
    public String name() {
        return DETECT_INTENT;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        TaskDefinition task = registry.require(ctx.getTaskId());
        StageDefinition stage = registry.stage(task, ctx.getStageId());
        List<Intent> allowed = allowed(task, ctx.getStageState());
        if (allowed.size() == 1) {
            return StepOutcome.ok(Map.of("intent", allowed.get(0).name()));
        }
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("intent", Schemas.oneOf(allowed.stream().map(i -> i.name().toLowerCase(Locale.ROOT)).toList(), "Намерение пользователя"));
        if (allowed.contains(Intent.QUESTION)) {
            properties.put("question", Schemas.oneOf(task.questions().stream().map(QuestionDefinition::getName).toList(),
                    "Какой вопрос задан (только для intent=question)"));
        }
        Map<String, Object> args = llm.call(LlmCall.of(prompt(task, stage, ctx, allowed), ctx.getText(),
                Schemas.function(FUNCTION, "Определяет, чего хочет пользователь в сообщении", properties, "intent")));
        Intent intent = parse(Args.text(args, "intent"), allowed);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("intent", intent.name());
        if (intent == Intent.QUESTION) {
            data.put("question", Args.text(args, "question"));
        }
        return StepOutcome.ok(data);
    }

    /** Намерения, возможные в текущем состоянии: CONFIRM и DECLINE только когда этап ждёт подтверждения. */
    List<Intent> allowed(TaskDefinition task, StageState state) {
        List<Intent> intents = new ArrayList<>(List.of(Intent.DIALOG));
        if (!task.questions().isEmpty()) {
            intents.add(Intent.QUESTION);
        }
        if (task.finishIntents().contains(Scope.STAGE)) {
            intents.add(Intent.FINISH_STAGE);
        }
        if (task.finishIntents().contains(Scope.TASK)) {
            intents.add(Intent.FINISH_TASK);
        }
        if (state == StageState.AWAITING_CONFIRMATION) {
            intents.add(Intent.CONFIRM);
            intents.add(Intent.DECLINE);
        }
        return intents;
    }

    private static Intent parse(String raw, List<Intent> allowed) {
        if (raw == null) {
            return Intent.DIALOG;
        }
        return allowed.stream().filter(i -> i.name().equalsIgnoreCase(raw)).findFirst().orElse(Intent.DIALOG);
    }

    private static String prompt(TaskDefinition task, StageDefinition stage, StepContext ctx, List<Intent> allowed) {
        StringBuilder sb = new StringBuilder("Ты определяешь, чего хочет пользователь своим сообщением. Задача: «")
                .append(task.title()).append("» — ").append(task.description()).append(". Этап: ").append(ctx.getStageId()).append(".\n");
        ctx.getState().pendingQuestion().ifPresent(q -> sb.append("Агент ждёт ответа на свой вопрос: «").append(q.getText())
                .append("». Ответ на него — это dialog.\n"));
        if (ctx.getStageState() == StageState.AWAITING_CONFIRMATION) {
            sb.append("Агент предложил действие и ждёт подтверждения.\n");
        }
        sb.append("Варианты намерения (intent):\n");
        for (Intent intent : allowed) {
            sb.append("- ").append(intent.name().toLowerCase(Locale.ROOT)).append(" — ").append(describe(intent, task, stage)).append(";\n");
        }
        return sb.append("Ничего не выдумывай. Если сомневаешься между dialog и другим вариантом — выбери dialog.").toString();
    }

    private static String describe(Intent intent, TaskDefinition task, StageDefinition stage) {
        return switch (intent) {
            case DIALOG -> stage.dialogDescription();
            case QUESTION -> "пользователь задаёт вопрос по задаче (" + String.join("; ",
                    task.questions().stream().map(q -> q.getName() + ": " + q.getDescription()).toList()) + ")";
            case FINISH_STAGE -> "просит завершить текущий этап";
            case FINISH_TASK -> "просит завершить задачу целиком";
            case CONFIRM -> "подтверждает предложенное агентом действие («да», «завершаем»)";
            case DECLINE -> "отказывается от предложенного действия и хочет продолжить";
        };
    }
}
