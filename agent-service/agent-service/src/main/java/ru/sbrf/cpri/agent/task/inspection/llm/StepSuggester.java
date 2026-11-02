package ru.sbrf.cpri.agent.task.inspection.llm;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.domain.model.LlmCall;
import ru.sbrf.cpri.agent.service.client.LlmGateway;
import ru.sbrf.cpri.agent.task.inspection.model.Catalog;
import ru.sbrf.cpri.agent.task.inspection.model.Part;
import ru.sbrf.cpri.agent.task.inspection.model.Step;
import ru.sbrf.cpri.agent.util.Args;
import ru.sbrf.cpri.agent.util.Schemas;

/**
 * Какие шаги каталога хотя бы похожи на названное пользователем, когда точного совпадения нет (suggest_steps). Строгая сверка
 * {@link StepMatcher} отбрасывает названия с опечатками и ошибками распознавания речи; здесь модели разрешено сверять по звучанию
 * и смыслу, но вернуть она может лишь немного шагов, а выбирает из них пользователь.
 */
@Component
@RequiredArgsConstructor
public class StepSuggester {

    public static final String FUNCTION = "suggest_steps";
    /** Больше пользователю не показать: длинный список он читать не станет, а модель при нём перестаёт отличать похожее. */
    public static final int MAX_SUGGESTIONS = 5;

    private final LlmGateway llm;

    /** Похожие шаги от самого похожего; пусто, если модель ничего похожего не нашла. */
    public List<Step> suggest(Part part, Catalog catalog) {
        StepListing listing = new StepListing(catalog.steps());
        Map<String, Object> args = llm.call(LlmCall.matching(prompt(listing), StepMatcher.searchText(part), Schemas.function(FUNCTION,
                "Перечисляет шаги, похожие на названное пользователем",
                Map.of("step_ids", Schemas.array(Map.of("type", "string"), "Номера похожих шагов от самого похожего, например S12")), "step_ids")));
        return Args.list(args, "step_ids").stream().map(listing::step).filter(Objects::nonNull).distinct().limit(MAX_SUGGESTIONS).toList();
    }

    private static String prompt(StepListing listing) {
        return "Ты помогаешь заполнить обследование по голосовой диктовке. Пользователь назвал шаг, но в списке нет шага с таким названием: "
                + "в тексте могли быть ошибки распознавания речи, опечатки, перестановка слов, сокращения или другие слова вместо названия. "
                + "Перечисли номера не более " + MAX_SUGGESTIONS + " шагов, которые он, скорее всего, имел в виду, от самого похожего к менее "
                + "похожему. Опирайся на сходство написания и звучания слов, на смысл и синонимы.\n"
                + "Правила:\n"
                + "1. Шаг, у которого нет ничего общего с названным ни по написанию, ни по звучанию, ни по смыслу, не перечисляй: "
                + "если похожих нет — пустой список.\n"
                + "2. Значение (если показано) нужно только чтобы понять фразу; шаг по нему не подбирай.\n"
                + "3. Ничего не выдумывай, используй только номера из списка.\n"
                + "\nШаги по группам (номер: название):\n" + listing.renderNames();
    }
}
