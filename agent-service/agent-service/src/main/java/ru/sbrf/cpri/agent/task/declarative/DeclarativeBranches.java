package ru.sbrf.cpri.agent.task.declarative;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ru.sbrf.cpri.agent.domain.model.OptionView;
import ru.sbrf.cpri.agent.task.spi.BranchContext;
import ru.sbrf.cpri.agent.task.spi.BranchHandler;
import ru.sbrf.cpri.agent.task.spi.BranchResult;
import ru.sbrf.cpri.agent.task.spi.FieldDefinition;

/**
 * Ветви типовых этапов по умолчанию. Значение не нашлось среди вариантов или не число: уточнение с вариантами (сначала то, что
 * это сообщение уже записало). Отказ основного сервиса: объяснение причины, данные сохранены.
 */
final class DeclarativeBranches implements BranchHandler {

    private final SpecIndex index;
    private final DeclarativeTexts texts;

    DeclarativeBranches(SpecIndex index, DeclarativeTexts texts) {
        this.index = index;
        this.texts = texts;
    }

    @Override
    public BranchResult handle(BranchContext ctx) {
        return switch (ctx.getNegativeKind()) {
            case DeclarativeSteps.VALUE_NOT_FOUND -> clarify(ctx, DeclarativeSteps.CHOOSE_OPTION);
            case DeclarativeSteps.VALUE_UNFIT -> clarify(ctx, DeclarativeSteps.ASK_VALUE);
            case DeclarativeSteps.REQUEST_REJECTED -> BranchResult.reply(texts.requestRejected(String.valueOf(ctx.getPayload().get("reason"))));
            default -> BranchResult.reply(texts.unexpected());
        };
    }

    private BranchResult clarify(BranchContext ctx, String kind) {
        FieldDefinition field = index.field(String.valueOf(ctx.getPayload().get("field")));
        String raw = String.valueOf(ctx.getPayload().get("raw"));
        boolean options = DeclarativeSteps.CHOOSE_OPTION.equals(kind);
        String question = options ? texts.notFound(field, raw, ctx.getAttempts()) : texts.unfit(field, raw, ctx.getAttempts());
        List<RecordedValue> recorded = MessageOutcomes.recorded(index, ctx.getStep().getResults());
        String text = recorded.isEmpty() ? question : texts.recorded(recorded) + " " + question;
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("field", field.getName());
        context.put("raw", raw);
        return BranchResult.clarify(kind, text, options ? optionsOf(ctx) : List.of(), context);
    }

    private static List<OptionView> optionsOf(BranchContext ctx) {
        if (!(ctx.getPayload().get("options") instanceof List<?> list)) {
            return List.of();
        }
        return list.stream().filter(Map.class::isInstance).map(o -> (Map<?, ?>) o)
                .map(o -> new OptionView(String.valueOf(o.get("id")), String.valueOf(o.get("label")))).toList();
    }
}
