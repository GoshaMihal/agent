package ru.sbrf.cpri.agent.task.projectreport.llm;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.domain.model.LlmCall;
import ru.sbrf.cpri.agent.service.client.LlmGateway;
import ru.sbrf.cpri.agent.task.projectreport.model.Term;
import ru.sbrf.cpri.agent.util.AliasMap;
import ru.sbrf.cpri.agent.util.Args;
import ru.sbrf.cpri.agent.util.Schemas;

/**
 * Какие значения ключа, реально встречающиеся у проектов, имел в виду пользователь: «Питер» → «Санкт-Петербург» (match_key_values).
 * Совпадение без учёта регистра и «ё» решается без модели. Иначе модель видит только значения ключа, а не проекты, поэтому запрос
 * один на терм, а не на проект.
 */
@Component
@RequiredArgsConstructor
public class KeyValueMatcher {

    public static final String FUNCTION = "match_key_values";
    /** Сколько значений ключа отдавать модели за раз: на длинных списках она теряет значения и путает соседние. */
    public static final int CHUNK_SIZE = 200;

    private final LlmGateway llm;

    public Set<String> match(Term term, Collection<String> realValues) {
        List<String> values = realValues.stream().filter(v -> v != null && !v.isBlank()).distinct().toList();
        if (values.isEmpty()) {
            return Set.of();
        }
        String wanted = normalize(term.getValue());
        Set<String> exact = new LinkedHashSet<>();
        values.stream().filter(v -> normalize(v).equals(wanted)).forEach(exact::add);
        if (!exact.isEmpty()) {
            return exact;
        }
        Set<String> found = new LinkedHashSet<>();
        for (int from = 0; from < values.size(); from += CHUNK_SIZE) {
            found.addAll(askModel(term, values.subList(from, Math.min(from + CHUNK_SIZE, values.size()))));
        }
        return found;
    }

    private Set<String> askModel(Term term, List<String> chunk) {
        AliasMap<String> aliases = new AliasMap<>("V", chunk);
        StringBuilder prompt = new StringBuilder("Пользователь составляет отчёт по проектам и назвал значение ключа. Выбери из списка значения, "
                + "которые он мог иметь в виду.\n"
                + "Подходит значение, которым пользователь назвал ТОТ ЖЕ объект: другая форма слова или падеж, сокращение, разговорное или "
                + "прежнее название («Питер» — «Санкт-Петербург», «Екб» — «Екатеринбург»), опечатка или ошибка распознавания речи.\n"
                + "Не подходит значение, которое называет ДРУГОЙ объект (другой город, другая улица, другой банк), даже если слова похожи "
                + "окончанием, длиной или смыслом: «Питер» не подходит к «Екатеринбург», «Самара» не подходит к «Казань». Если сомневаешься — не включай. "
                + "Если подходящих нет — верни пустой список. Верни номера подходящих значений. Ничего не выдумывай.\n"
                + "\nЗначения ключа (номер: значение):\n");
        aliases.aliases().forEach(alias -> prompt.append(alias).append(": ").append(aliases.resolve(alias)).append('\n'));
        String key = term.getKeyLabel() == null ? term.getKeyName() : term.getKeyLabel();
        Map<String, Object> args = llm.call(LlmCall.matching(prompt.toString(), "Ключ «" + key + "», значение пользователя: «" + term.getValue() + "»",
                Schemas.function(FUNCTION, "Выбирает значения ключа, которые имел в виду пользователь",
                        Map.of("values", Schemas.array(Map.of("type", "string"), "Номера подходящих значений, например V3")), "values")));
        Set<String> found = new LinkedHashSet<>();
        Args.list(args, "values").stream().map(aliases::resolve).filter(Objects::nonNull).forEach(found::add);
        return found;
    }

    private static String normalize(String text) {
        return text.trim().toLowerCase(Locale.ROOT).replace('ё', 'е').replaceAll("\\s+", " ");
    }
}
