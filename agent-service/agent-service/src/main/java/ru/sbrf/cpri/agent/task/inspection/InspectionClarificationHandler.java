package ru.sbrf.cpri.agent.task.inspection;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.inspection.llm.ReplyInterpreter;
import ru.sbrf.cpri.agent.task.inspection.llm.AskedQuestion;
import ru.sbrf.cpri.agent.task.inspection.llm.InterpretedReply;
import ru.sbrf.cpri.agent.task.inspection.model.Catalog;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionState;
import ru.sbrf.cpri.agent.task.inspection.model.Part;
import ru.sbrf.cpri.agent.task.inspection.model.Step;
import ru.sbrf.cpri.agent.domain.model.PendingQuestion;
import ru.sbrf.cpri.agent.task.spi.ClarificationHandler;
import ru.sbrf.cpri.agent.task.spi.ClarificationResult;
import ru.sbrf.cpri.agent.task.spi.StepContext;

/**
 * Разбор ответа на уточнение (resolve_clarification) для обследования. Три исхода: ответ (шаг, переименование или значение),
 * прямое указание пропустить, всё остальное — уточнение продолжается.
 */
@Component
@RequiredArgsConstructor
public class InspectionClarificationHandler implements ClarificationHandler {

    private final ReplyInterpreter interpreter;
    private final InspectionTexts texts;

    @Override
    public ClarificationResult resolve(StepContext ctx, PendingQuestion question, String reply) {
        InspectionState state = new InspectionState(ctx.getState());
        AskedQuestion asked = asked(question, state.catalog());
        InterpretedReply answer = interpreter.interpret(reply, asked);
        return switch (answer.getAction()) {
            case SKIP -> ClarificationResult.skip(Map.of("batch", state.batch().withSkipped(fragmentOf(question)).toState()));
            case VALUE -> ClarificationResult.answer(payload(asked.getStep() == null ? null : asked.getStep().getId(), answer.getValue()));
            case RENAME -> rename(answer);
            case CHOOSE -> choose(answer, asked);
            case UNCLEAR -> ClarificationResult.unrecognized(Map.of());
        };
    }

    @Override
    public String reaskText(StepContext ctx, PendingQuestion question, int attempts) {
        InspectionState state = new InspectionState(ctx.getState());
        AskedQuestion asked = asked(question, state.catalog());
        Part part = new Part(asked.getFragment(), (String) question.getContext().get("mention"), (String) question.getContext().get("groupMention"),
                (String) question.getContext().get("value"), Boolean.TRUE.equals(question.getContext().get("changeExisting")),
                asked.getStep() == null ? null : asked.getStep().getId(), attempts);
        return texts.question(question.getKind(), part, asked.getStep(), asked.getCandidates(), state.filled());
    }

    /** Пользователь назвал шаг своими словами: он ищется заново во всём каталоге. */
    private static ClarificationResult rename(InterpretedReply answer) {
        if (answer.getMention() == null) {
            return ClarificationResult.unrecognized(Map.of());
        }
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("stepMention", answer.getMention());
        patch.put("groupMention", null);
        patch.put("stepId", null);
        if (answer.getValue() != null) {
            patch.put("value", answer.getValue());
        }
        return ClarificationResult.answer(patch);
    }

    private static ClarificationResult choose(InterpretedReply answer, AskedQuestion asked) {
        Step step = answer.getStep();
        // На ответ одной группой модель подставляет и первый шаг списка — шаг не из названной группы не считается.
        if (step != null && answer.getGroup() != null && !step.getGroupName().equals(answer.getGroup())) {
            step = null;
        }
        if (step == null && answer.getMention() != null) {
            return rename(answer);
        }
        if (step == null && answer.getGroup() != null) {
            List<Step> inGroup = asked.getCandidates().stream().filter(c -> c.getGroupName().equals(answer.getGroup())).toList();
            if (inGroup.size() == 1) {
                step = inGroup.get(0);
            } else if (inGroup.size() > 1 && inGroup.size() < asked.getCandidates().size()) {
                return ClarificationResult.unrecognized(Map.of("candidateIds", inGroup.stream().map(Step::getId).toList()));
            }
        }
        return step == null ? ClarificationResult.unrecognized(Map.of()) : ClarificationResult.answer(payload(step.getId(), answer.getValue()));
    }

    private static Map<String, Object> payload(String stepId, String value) {
        Map<String, Object> patch = new LinkedHashMap<>();
        if (stepId != null) {
            patch.put("stepId", stepId);
        }
        if (value != null) {
            patch.put("value", value);
        }
        return patch;
    }

    private static String fragmentOf(PendingQuestion question) {
        return String.valueOf(question.getContext().getOrDefault("fragment", ""));
    }

    private static AskedQuestion asked(PendingQuestion question, Catalog catalog) {
        Map<String, Object> context = question.getContext();
        Step step = catalog.step((String) context.get("stepId"));
        List<Step> candidates = context.get("candidateIds") instanceof List<?> ids
                ? ids.stream().map(id -> catalog.step(String.valueOf(id))).filter(Objects::nonNull).toList() : List.of();
        return new AskedQuestion(question.getKind(), question.getText(), (String) context.get("fragment"), step, candidates);
    }
}
