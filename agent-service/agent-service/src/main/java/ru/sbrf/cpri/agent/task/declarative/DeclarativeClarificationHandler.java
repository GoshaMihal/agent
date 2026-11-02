package ru.sbrf.cpri.agent.task.declarative;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import ru.sbrf.cpri.agent.domain.model.LlmCall;
import ru.sbrf.cpri.agent.domain.model.OptionView;
import ru.sbrf.cpri.agent.domain.model.PendingQuestion;
import ru.sbrf.cpri.agent.service.client.LlmGateway;
import ru.sbrf.cpri.agent.task.spi.ClarificationHandler;
import ru.sbrf.cpri.agent.task.spi.ClarificationResult;
import ru.sbrf.cpri.agent.task.spi.FieldDefinition;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.util.AliasMap;
import ru.sbrf.cpri.agent.util.Args;
import ru.sbrf.cpri.agent.util.Schemas;

/**
 * Разбор ответа на уточнение типовой задачи (resolve_clarification): выбран вариант, названо значение, просьба пропустить или
 * ничего из этого. Название варианта, совпавшее точно, модель не разбирает.
 */
final class DeclarativeClarificationHandler implements ClarificationHandler {

    static final String FUNCTION = "interpret_option_reply";

    private final SpecIndex index;
    private final LlmGateway llm;
    private final DeclarativeTexts texts;

    DeclarativeClarificationHandler(SpecIndex index, LlmGateway llm, DeclarativeTexts texts) {
        this.index = index;
        this.llm = llm;
        this.texts = texts;
    }

    @Override
    public ClarificationResult resolve(StepContext ctx, PendingQuestion question, String reply) {
        boolean choosing = DeclarativeSteps.CHOOSE_OPTION.equals(question.getKind());
        Optional<OptionView> exact = choosing ? FieldResolver.exact(question.getOptions(), reply) : Optional.empty();
        if (exact.isPresent()) {
            return ClarificationResult.answer(Map.of("raw", exact.get().getId()));
        }
        AliasMap<OptionView> aliases = new AliasMap<>("O", question.getOptions());
        List<String> actions = choosing ? List.of("choose", "skip", "unclear") : List.of("value", "skip", "unclear");
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("action", Schemas.oneOf(actions, "Что ответил пользователь"));
        if (choosing && !aliases.isEmpty()) {
            properties.put("option", Schemas.oneOf(aliases.aliases(), "Номер выбранного варианта"));
        }
        if (!choosing) {
            properties.put("value", Schemas.string("Значение словами пользователя"));
        }
        Map<String, Object> args = llm.call(LlmCall.of(prompt(question, aliases, choosing), reply, Schemas.function(FUNCTION,
                "Определяет, что пользователь ответил на вопрос агента", properties, "action")));
        String action = Args.text(args, "action");
        if ("skip".equals(action)) {
            return ClarificationResult.skip(Map.of());
        }
        if (choosing && "choose".equals(action)) {
            OptionView chosen = aliases.resolve(Args.text(args, "option"));
            return chosen == null ? ClarificationResult.unrecognized(Map.of()) : ClarificationResult.answer(Map.of("raw", chosen.getId()));
        }
        if (!choosing && "value".equals(action)) {
            String value = Args.text(args, "value");
            return ClarificationResult.answer(Map.of("raw", value == null ? reply.trim() : value));
        }
        return ClarificationResult.unrecognized(Map.of());
    }

    @Override
    public String reaskText(StepContext ctx, PendingQuestion question, int attempts) {
        FieldDefinition field = index.field(String.valueOf(question.getContext().get("field")));
        String raw = String.valueOf(question.getContext().get("raw"));
        return DeclarativeSteps.CHOOSE_OPTION.equals(question.getKind()) ? texts.notFound(field, raw, attempts) : texts.unfit(field, raw, attempts);
    }

    private static String prompt(PendingQuestion question, AliasMap<OptionView> aliases, boolean choosing) {
        StringBuilder sb = new StringBuilder("Агент задал пользователю вопрос:\n«").append(question.getText()).append("»\n");
        if (choosing && !aliases.isEmpty()) {
            sb.append("Варианты (номер / название):\n").append(aliases.render(OptionView::getLabel));
        }
        List<String> meanings = new ArrayList<>();
        meanings.add(choosing ? "choose — указал один из вариантов (названием, описанием или номером): верни его номер в option"
                : "value — назвал значение: верни его в value");
        meanings.add("skip — просит пропустить, не знает ответа или затрудняется");
        meanings.add("unclear — ответ понять невозможно, в том числе если пользователь говорит о другом");
        return sb.append("Определи, что ответил пользователь (action):\n- ").append(String.join(";\n- ", meanings).toLowerCase(Locale.ROOT))
                .append(".\nНичего не выдумывай.").toString();
    }
}
