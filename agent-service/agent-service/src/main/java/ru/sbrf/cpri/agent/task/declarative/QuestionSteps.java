package ru.sbrf.cpri.agent.task.declarative;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ru.sbrf.cpri.agent.domain.model.LlmCall;
import ru.sbrf.cpri.agent.service.client.LlmGateway;
import ru.sbrf.cpri.agent.task.spi.CollectedValues;
import ru.sbrf.cpri.agent.task.spi.QuestionContext;
import ru.sbrf.cpri.agent.task.spi.QuestionParam;
import ru.sbrf.cpri.agent.task.spi.QuestionSpec;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepFunction;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;
import ru.sbrf.cpri.agent.util.Args;
import ru.sbrf.cpri.agent.util.JsonUtils;
import ru.sbrf.cpri.agent.util.Schemas;

/**
 * Шаги типового вопроса: извлечь аргументы из сообщения, получить данные у источника, ответить по ним (extract_params,
 * fetch_data, compose_answer). Какой вопрос задан, шаги узнают из результата распознавания намерения. Вопрос только читает:
 * изменений состояния шаги не возвращают.
 */
final class QuestionSteps {

    static final String EXTRACT_FUNCTION = "extract_params";
    static final String ANSWER_FUNCTION = "compose_answer";

    private final SpecIndex index;
    private final LlmGateway llm;
    private final DeclarativeTexts texts;

    QuestionSteps(SpecIndex index, LlmGateway llm, DeclarativeTexts texts) {
        this.index = index;
        this.llm = llm;
        this.texts = texts;
    }

    List<StepFunction> all() {
        return List.of(step(DeclarativeSteps.EXTRACT_PARAMS, this::extractParams), step(DeclarativeSteps.FETCH_DATA, this::fetchData),
                step(DeclarativeSteps.COMPOSE_ANSWER, this::composeAnswer));
    }

    private QuestionSpec question(StepContext ctx) {
        String name = String.valueOf(ctx.getResults().data(DeclarativeSteps.DETECT_INTENT, -1).get("question"));
        return index.spec().getQuestions().stream().filter(q -> q.getName().equals(name)).findFirst()
                .orElseThrow(() -> new IllegalStateException("Нет вопроса " + name));
    }

    private StepOutcome extractParams(StepContext ctx) {
        QuestionSpec question = question(ctx);
        Map<String, Object> properties = new LinkedHashMap<>();
        for (QuestionParam param : question.getParams()) {
            properties.put(param.getName(), Schemas.string(param.getDescription()));
        }
        Map<String, Object> args = llm.call(LlmCall.of("Ты достаёшь из вопроса пользователя аргументы: «" + question.getDescription()
                + "». Если аргумента в сообщении нет — не включай его. Ничего не выдумывай.", ctx.getText(),
                Schemas.function(EXTRACT_FUNCTION, "Достаёт аргументы вопроса", properties)));
        Map<String, Object> params = new LinkedHashMap<>();
        for (QuestionParam param : question.getParams()) {
            String value = Args.text(args, param.getName());
            if (value != null) {
                params.put(param.getName(), value);
            }
        }
        return StepOutcome.ok(Map.of("params", params));
    }

    private StepOutcome fetchData(StepContext ctx) {
        QuestionSpec question = question(ctx);
        Object params = ctx.getResults().data(DeclarativeSteps.EXTRACT_PARAMS, -1).get("params");
        @SuppressWarnings("unchecked")
        Map<String, Object> asked = params instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
        Object data = question.getSource().fetch(new QuestionContext(FieldStates.collected(index, ctx.getState()), asked, ctx.getUserId()));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("data", data);
        return StepOutcome.ok(result);
    }

    private StepOutcome composeAnswer(StepContext ctx) {
        QuestionSpec question = question(ctx);
        CollectedValues values = FieldStates.collected(index, ctx.getState());
        StringBuilder prompt = new StringBuilder("Ты отвечаешь на вопрос пользователя по задаче «").append(index.spec().getTitle())
                .append("». Вопрос: ").append(question.getDescription()).append(".\n");
        if (!values.names().isEmpty()) {
            prompt.append("Введённые значения:\n");
            values.getValues().forEach((name, value) -> prompt.append("- ").append(name).append(": ").append(value.getLabel()).append('\n'));
        }
        Object data = ctx.getResults().data(DeclarativeSteps.FETCH_DATA, -1).get("data");
        if (data != null) {
            prompt.append("Данные:\n").append(JsonUtils.toJson(data)).append('\n');
        }
        prompt.append("Ответь коротко по-русски, используя только эти данные. Ничего не выдумывай. Говори о себе в мужском роде.");
        Map<String, Object> args = llm.call(LlmCall.of(prompt.toString(), ctx.getText(), Schemas.function(ANSWER_FUNCTION,
                "Готовый ответ пользователю", Map.of("reply", Schemas.string("Текст ответа")), "reply")));
        String reply = Args.text(args, "reply");
        return StepOutcome.ok(Map.of("reply", reply == null ? texts.noAnswer() : reply));
    }

    private static StepFunction step(String name, java.util.function.Function<StepContext, StepOutcome> body) {
        return new StepFunction() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public StepOutcome execute(StepContext ctx) {
                return body.apply(ctx);
            }
        };
    }
}
