package ru.sbrf.cpri.agent.task.inspection.llm;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.inspection.model.AnswerType;
import ru.sbrf.cpri.agent.task.inspection.model.Step;
import ru.sbrf.cpri.agent.domain.model.LlmCall;
import ru.sbrf.cpri.agent.service.client.LlmGateway;
import ru.sbrf.cpri.agent.util.Args;
import ru.sbrf.cpri.agent.util.Numbers;
import ru.sbrf.cpri.agent.util.Schemas;

/** Приводит значение пользователя к формату шага: вариант, число, текст или дата. */
@Component
@RequiredArgsConstructor
public class ValueMatcher {

    public static final String FUNCTION = "match_value";
    public static final String NUMBER_FUNCTION = "extract_number";
    public static final String OPTION_FUNCTION = "match_option";

    private final LlmGateway llm;

    /** Для каждого шага из списка, к которому значение подходит, — значение в его формате. */
    public Map<String, String> match(String value, List<Step> steps) {
        Map<String, String> fits = new LinkedHashMap<>();
        if (value == null || value.isBlank()) {
            return fits;
        }
        Optional<String> digits = Numbers.parse(value);
        List<Step> numeric = steps.stream().filter(s -> s.getType() == AnswerType.NUMBER).toList();
        if (!numeric.isEmpty()) {
            // Число одно для всех числовых шагов — модель переводит слова в число один раз.
            String number = digits.orElseGet(() -> extractNumber(value));
            if (number != null) {
                numeric.forEach(s -> fits.put(s.getId(), number));
            }
        }
        for (Step step : steps) {
            // Число — не ответ на «Да/Нет»: модель сопоставляла «10» с «Да».
            if (step.getType() == AnswerType.SELECT && !(digits.isPresent() && !hasNumericOption(step))) {
                matchOption(value, step).ifPresent(option -> fits.put(step.getId(), option));
            }
        }
        List<Step> texts = steps.stream().filter(s -> s.getType() == AnswerType.TEXT || s.getType() == AnswerType.DATE).toList();
        if (!texts.isEmpty()) {
            matchText(value, texts, fits);
        }
        return fits;
    }

    /** Число, названное словами («пять», «полтора») или цифрами; null — числа нет. */
    private String extractNumber(String value) {
        String prompt = "Пользователь назвал значение, которое должно быть числом. Переведи его в число: оно может "
                + "быть названо цифрами или словами (\"пять\" → 5, \"двадцать пять\" → 25, \"полтора\" → 1.5, "
                + "\"три с половиной\" → 3.5). Единицы измерения не пересчитывай. Если числа в словах пользователя "
                + "нет — found=false. Ничего не придумывай.";
        Map<String, Object> args = llm.call(LlmCall.of(prompt, value, Schemas.function(NUMBER_FUNCTION,
                "Переводит значение пользователя в число",
                Map.of("found", Schemas.bool("Есть ли в словах пользователя число"), "number", Schemas.number("Число (если found=true)")),
                "found")));
        return Args.flag(args, "found") ? Numbers.parse(args.get("number")).orElse(null) : null;
    }

    /** Вариант select-шага: модель выбирает только из enum вариантов, а не пересказывает слова пользователя. */
    private Optional<String> matchOption(String value, Step step) {
        StringBuilder options = new StringBuilder();
        for (int i = 0; i < step.getOptions().size(); i++) {
            options.append(i + 1).append(". ").append(step.getOptions().get(i)).append('\n');
        }
        String prompt = "Пользователь отвечает на вопрос «" + step.getQuestion() + "». Варианты ответа:\n" + options
                + "Определи, какой вариант он выбрал. Вариант можно назвать не дословно: частью его текста, синонимом, "
                + "сокращением, другой формой слова, разговорной формулировкой того же самого или номером в списке — "
                + "тогда верни точный текст этого варианта. Если названо то, чего среди вариантов нет, или что-то лишь "
                + "отдалённо похожее — верни \"" + Schemas.UNCLEAR + "\". Не выбирай вариант наугад.";
        List<String> values = new ArrayList<>(step.getOptions());
        values.add(Schemas.UNCLEAR);
        Map<String, Object> args = llm.call(LlmCall.of(prompt, value, Schemas.function(OPTION_FUNCTION,
                "Выбирает вариант ответа, который назвал пользователь",
                Map.of("option", Schemas.oneOf(values, "Точный текст варианта или unclear")), "option")));
        String option = Args.text(args, "option");
        return step.getOptions().stream().filter(o -> o.equalsIgnoreCase(option)).findFirst();
    }

    /** Текст и дата — словами пользователя, если модель подтвердила, что это ответ на вопрос шага. */
    private void matchText(String value, List<Step> steps, Map<String, String> fits) {
        StepListing listing = new StepListing(steps);
        String prompt = "Пользователь заполняет обследование и назвал значение. Для КАЖДОГО шага из списка определи, "
                + "действительно ли это значение — ответ на вопрос шага. Если да — верни значение словами "
                + "пользователя, иначе пустую строку. Ничего не придумывай.\n"
                + "\nШаги (номер / группа: \"вопрос\" (тип)):\n" + listing.render();
        Map<String, Object> result = Schemas.object(Map.of(
                "step_id", Schemas.oneOf(listing.aliases(), "Номер шага"),
                "value", Schemas.string("Значение словами пользователя или пустая строка")), "step_id", "value");
        Map<String, Object> args = llm.call(LlmCall.of(prompt, value, Schemas.function(FUNCTION,
                "Проверяет, отвечает ли значение пользователя на вопросы шагов",
                Map.of("results", Schemas.array(result, "Результат по каждому шагу")), "results")));
        for (Map<String, Object> r : Args.objects(args, "results")) {
            Step step = listing.step(r.get("step_id"));
            String text = Args.text(r, "value");
            if (step != null && step.accepts(text)) {
                fits.put(step.getId(), text);
            }
        }
    }

    private static boolean hasNumericOption(Step step) {
        return step.getOptions().stream().anyMatch(o -> Numbers.parse(o).isPresent());
    }
}
