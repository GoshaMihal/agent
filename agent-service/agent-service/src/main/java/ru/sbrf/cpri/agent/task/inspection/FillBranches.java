package ru.sbrf.cpri.agent.task.inspection;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.inspection.model.Catalog;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionState;
import ru.sbrf.cpri.agent.task.inspection.model.Part;
import ru.sbrf.cpri.agent.task.inspection.model.Step;
import ru.sbrf.cpri.agent.domain.model.OptionView;
import ru.sbrf.cpri.agent.task.spi.BranchContext;
import ru.sbrf.cpri.agent.task.spi.BranchHandler;
import ru.sbrf.cpri.agent.task.spi.BranchResult;
import ru.sbrf.cpri.agent.task.spi.OkStepOutcome;

/**
 * Ветви этапа заполнения. Реплика без шагов — готовый ответ. Негативный исход части — уточнение (CHOOSE_STEP, ASK_OPTION,
 * ASK_NUMBER, ASK_TEXT): сначала то, что уже записано этим сообщением, затем вопрос. Текст зависит от числа попыток: после
 * двух безуспешных кругов предлагается пропустить пункт.
 */
@Component
@RequiredArgsConstructor
public class FillBranches implements BranchHandler {

    private final InspectionTexts texts;

    @Override
    public BranchResult handle(BranchContext ctx) {
        if (InspectionSteps.NOTHING_RECOGNIZED.equals(ctx.getNegativeKind())) {
            return BranchResult.reply(texts.nothingRecognized());
        }
        InspectionState state = new InspectionState(ctx.getStep().getState());
        Catalog catalog = state.catalog();
        Part part = Part.fromPayload(ctx.getStep().getItem()).withAttempts(ctx.getAttempts());
        String stepId = stepId(ctx, part);
        Step step = catalog.step(stepId);
        List<Step> candidates = candidates(ctx, catalog);
        String kind = kindOf(ctx.getNegativeKind(), step);
        String question = texts.question(kind, part, step, candidates, state.filled());
        String text = texts.saved(savedByThisMessage(ctx), catalog) + question;
        return BranchResult.clarify(kind, text, options(kind, step, candidates), context(part, stepId, candidates));
    }

    private static String stepId(BranchContext ctx, Part part) {
        Object fromNegative = ctx.getPayload().get("stepId");
        if (fromNegative != null) {
            return fromNegative.toString();
        }
        return part.getStepId();
    }

    private static List<Step> candidates(BranchContext ctx, Catalog catalog) {
        if (!(ctx.getPayload().get("candidates") instanceof List<?> ids)) {
            return List.of();
        }
        return ids.stream().map(id -> catalog.step(String.valueOf(id))).filter(java.util.Objects::nonNull).toList();
    }

    private static String kindOf(String negativeKind, Step step) {
        if (!InspectionSteps.VALUE_UNFIT.equals(negativeKind) || step == null) {
            return ClarificationKinds.CHOOSE_STEP;
        }
        return switch (step.getType()) {
            case SELECT -> ClarificationKinds.ASK_OPTION;
            case NUMBER -> ClarificationKinds.ASK_NUMBER;
            case TEXT, DATE -> ClarificationKinds.ASK_TEXT;
        };
    }

    private static List<OptionView> options(String kind, Step step, List<Step> candidates) {
        if (ClarificationKinds.ASK_OPTION.equals(kind)) {
            return step.getOptions().stream().map(o -> new OptionView(o, o)).toList();
        }
        return candidates.stream().map(c -> new OptionView(c.getId(), InspectionTexts.stepRef(c))).toList();
    }

    /** Что нужно, чтобы разобрать ответ на этот вопрос: фраза пользователя, шаг и показанные кандидаты. */
    private static Map<String, Object> context(Part part, String stepId, List<Step> candidates) {
        Map<String, Object> context = new LinkedHashMap<>();
        put(context, "fragment", part.getFragment());
        put(context, "mention", part.getStepMention());
        put(context, "groupMention", part.getGroupMention());
        put(context, "value", part.getValue());
        put(context, "stepId", stepId);
        context.put("changeExisting", part.isChangeExisting());
        context.put("candidateIds", candidates.stream().map(Step::getId).toList());
        return context;
    }

    private static void put(Map<String, Object> map, String key, Object value) {
        if (value != null) {
            map.put(key, value);
        }
    }

    /** Записанное в рамках этого сообщения: из результатов шагов write с признаком written. */
    private static Map<String, String> savedByThisMessage(BranchContext ctx) {
        Map<String, String> saved = new LinkedHashMap<>();
        for (var entry : new ArrayList<>(ctx.getStep().getResults().all())) {
            if (InspectionSteps.WRITE.equals(entry.getStepName()) && entry.getOutcome() instanceof OkStepOutcome ok
                    && Boolean.TRUE.equals(ok.getData().get("written"))) {
                saved.put(String.valueOf(ok.getData().get("stepId")), String.valueOf(ok.getData().get("value")));
            }
        }
        return saved;
    }
}
