package ru.sbrf.cpri.agent.task.inspection.llm;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.inspection.ClarificationKinds;
import ru.sbrf.cpri.agent.task.inspection.model.Step;
import ru.sbrf.cpri.agent.domain.model.LlmCall;
import ru.sbrf.cpri.agent.service.client.LlmGateway;
import ru.sbrf.cpri.agent.util.Args;
import ru.sbrf.cpri.agent.util.Schemas;

/**
 * Что пользователь ответил на уточнение (функция interpret_reply). Исхода «OTHER» (пользователь диктует другие шаги вместо
 * ответа) нет: пока идёт уточнение, к следующим заполнениям можно перейти только явной командой пропустить.
 */
@Component
@RequiredArgsConstructor
public class ReplyInterpreter {

    public static final String FUNCTION = "interpret_reply";

    private final LlmGateway llm;

    public enum Action { CHOOSE, RENAME, VALUE, SKIP, UNCLEAR }

    public InterpretedReply interpret(String reply, AskedQuestion asked) {
        List<Action> actions = actionsFor(asked);
        StepListing listing = new StepListing(asked.getCandidates());
        List<String> groups = asked.getCandidates().stream().map(Step::getGroupName).distinct().toList();
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("action", Schemas.oneOf(actions.stream().map(a -> a.name().toLowerCase(Locale.ROOT)).toList(), "Что ответил пользователь"));
        if (!listing.isEmpty()) {
            properties.put("step_id", Schemas.oneOf(listing.aliases(), "Номер выбранного шага"));
            properties.put("group", Schemas.oneOf(groups, "Выбранная группа"));
        }
        if (ClarificationKinds.CHOOSE_STEP.equals(asked.getKind())) {
            properties.put("step", Schemas.string("Шаг словами пользователя"));
        }
        properties.put("value", Schemas.string("Значение словами пользователя"));
        Map<String, Object> args = llm.call(LlmCall.of(prompt(asked, listing, actions), reply, Schemas.function(FUNCTION,
                "Определяет, что пользователь ответил на вопрос агента", properties, "action")));
        Action action = parse(Args.text(args, "action"), actions);
        String value = Args.text(args, "value");
        // Модель признала, что назван ответ, но не выделила его — значит, ответ и есть значение.
        if (action == Action.VALUE && value == null) {
            value = reply.trim();
        }
        String group = Args.text(args, "group");
        return new InterpretedReply(action, listing.step(args.get("step_id")), groups.contains(group) ? group : null, Args.text(args, "step"), value);
    }

    public static List<Action> actionsFor(AskedQuestion asked) {
        if (ClarificationKinds.CHOOSE_STEP.equals(asked.getKind())) {
            return asked.getCandidates().isEmpty() ? List.of(Action.RENAME, Action.SKIP, Action.UNCLEAR)
                    : List.of(Action.CHOOSE, Action.RENAME, Action.SKIP, Action.UNCLEAR);
        }
        return List.of(Action.VALUE, Action.SKIP, Action.UNCLEAR);
    }

    private static Action parse(String raw, List<Action> allowed) {
        if (raw == null) {
            return Action.UNCLEAR;
        }
        return allowed.stream().filter(a -> a.name().equalsIgnoreCase(raw)).findFirst().orElse(Action.UNCLEAR);
    }

    private static String prompt(AskedQuestion asked, StepListing listing, List<Action> actions) {
        StringBuilder sb = new StringBuilder("Ты помогаешь заполнять обследование. Агент задал пользователю вопрос:\n«").append(asked.getText()).append("»\n");
        if (asked.getFragment() != null) {
            sb.append("Вопрос касается фразы пользователя: «").append(asked.getFragment()).append("».\n");
        }
        if (asked.getStep() != null) {
            sb.append("Шаг, для которого нужно значение: ").append(StepListing.describe(asked.getStep())).append(".\n");
        }
        if (!listing.isEmpty()) {
            sb.append("Шаги, которые показали пользователю (номер / группа: \"вопрос\"):\n").append(listing.render());
        }
        sb.append("\nОпредели, что ответил пользователь (action):\n");
        for (Action action : actions) {
            sb.append("- ").append(action.name().toLowerCase(Locale.ROOT)).append(" — ").append(meaning(action, asked)).append(";\n");
        }
        return sb.append("step и value бери ТОЛЬКО из нового ответа пользователя, а не из вопроса и не из исходной фразы. "
                + "Если пользователь не отвечает на вопрос, а диктует другие шаги, — это unclear. Ничего не выдумывай.").toString();
    }

    private static String meaning(Action action, AskedQuestion asked) {
        return switch (action) {
            case CHOOSE -> "указал один из показанных шагов (названием, описанием или порядковым номером) — верни его "
                    + "номер в step_id; если назвал только группу, а шаг не называл — верни её в group; если сразу назвал "
                    + "новое значение — верни его в value. Просто «да» без указания шага — это не выбор, а unclear";
            case RENAME -> asked.getCandidates().isEmpty()
                    ? "назвал шаг по-другому или точнее — верни его в step, а значение, если назвал, — в value"
                    : "называет, какой шаг имел в виду, но этого шага нет среди показанных (или назвал его иначе) — верни "
                            + "его название словами пользователя в step, а значение, если назвал, — в value; group не заполняй";
            case VALUE -> "называет значение для этого шага — верни его в value";
            case SKIP -> "просит пропустить этот пункт, не знает ответа или затрудняется";
            case UNCLEAR -> "понять ответ невозможно";
        };
    }
}
