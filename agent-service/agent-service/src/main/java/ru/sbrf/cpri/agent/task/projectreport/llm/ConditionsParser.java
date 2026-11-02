package ru.sbrf.cpri.agent.task.projectreport.llm;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.client.dto.ProjectKeyDto;
import ru.sbrf.cpri.agent.client.dto.ProjectKeyValueDto;
import ru.sbrf.cpri.agent.domain.model.LlmCall;
import ru.sbrf.cpri.agent.service.client.LlmGateway;
import ru.sbrf.cpri.agent.task.projectreport.model.Conditions;
import ru.sbrf.cpri.agent.task.projectreport.model.ConditionsEdit;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportParams;
import ru.sbrf.cpri.agent.task.projectreport.model.Term;
import ru.sbrf.cpri.agent.util.AliasMap;
import ru.sbrf.cpri.agent.util.Args;
import ru.sbrf.cpri.agent.util.Schemas;

/**
 * Условия отчёта из сообщения пользователя. Первое сообщение делится на условия функцией parse_conditions: модель относит каждое
 * значение к ключу project-service по номеру из списка и угадывает ключ, если его не назвали. Союзы «и»/«или» значения не имеют:
 * подходит проект с любым из названных значений. Когда условия уже есть, сообщение — поправка: функция edit_conditions возвращает
 * только изменения (убрать, поменять значение или ключ, добавить), а то, что модель не назвала, остаётся как было. Если вернуть весь
 * список заново, всё забытое молча пропадало бы.
 */
@Component
@RequiredArgsConstructor
public class ConditionsParser {

    public static final String FUNCTION = "parse_conditions";
    public static final String EDIT_FUNCTION = "edit_conditions";

    private static final Pattern TERM_ID = Pattern.compile("T(\\d+)");

    private final LlmGateway llm;

    /**
     * Условия после сообщения; при поправке без изменений это те же {@code previous}. {@code params} — тип и дата отчёта, уже взятые
     * из сообщения отдельно: их слова похожи на названия и значения ключей («переформатирование»), но условиями не являются.
     */
    public Conditions parse(String text, List<ProjectKeyDto> keys, Conditions previous, ReportParams params) {
        AliasMap<ProjectKeyDto> aliases = new AliasMap<>("K", keys);
        return previous.isEmpty() ? fresh(text, aliases, params) : corrected(text, keys, aliases, previous, params);
    }

    private Conditions fresh(String text, AliasMap<ProjectKeyDto> aliases, ReportParams params) {
        Map<String, Object> args = llm.call(LlmCall.of(ConditionsPrompts.parse(aliases, params), text, Schemas.function(FUNCTION,
                "Разбивает сообщение на условия отчёта по проектам",
                Map.of("terms", termsSchema(aliases, "Условия: подходит проект, у которого совпало хотя бы одно")), "terms")));
        return new Conditions(termsOf(Args.list(args, "terms"), aliases, text));
    }

    private Conditions corrected(String text, List<ProjectKeyDto> keys, AliasMap<ProjectKeyDto> aliases, Conditions previous, ReportParams params) {
        List<Term> terms = previous.getTerms();
        List<String> termIds = IntStream.rangeClosed(1, terms.size()).mapToObj(i -> "T" + i).toList();
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("remove", Schemas.array(Schemas.oneOf(termIds, "Номер условия"), "Условия, которые пользователь отменил"));
        properties.put("change", Schemas.array(Schemas.object(Map.of(
                "term", Schemas.oneOf(termIds, "Номер условия, которое меняется"),
                "value", Schemas.string("Новое значение словами пользователя; не указывай, если значение не менялось"),
                "key", Schemas.oneOf(keyChoices(aliases), "Номер нового ключа; не указывай, если ключ не менялся")), "term"), "Изменённые условия"));
        properties.put("add", termsSchema(aliases, "Новые условия, которых ещё нет"));
        Map<String, Object> args = llm.call(LlmCall.of(ConditionsPrompts.correct(aliases, previous, params), text,
                Schemas.function(EDIT_FUNCTION, "Меняет условия отчёта по проектам: только то, что изменило сообщение", properties)));
        ConditionsEdit edit = editOf(args, keys, aliases, text, terms);
        return edit.isEmpty() ? previous : edit.applyTo(previous);
    }

    private ConditionsEdit editOf(Map<String, Object> args, List<ProjectKeyDto> keys, AliasMap<ProjectKeyDto> aliases, String text, List<Term> terms) {
        Set<Integer> removed = new LinkedHashSet<>();
        Args.list(args, "remove").forEach(id -> position(id, terms.size()).ifPresent(removed::add));
        Map<Integer, Term> replaced = new LinkedHashMap<>();
        for (Object item : Args.list(args, "change")) {
            if (item instanceof Map<?, ?> change) {
                changeOf(change, keys, aliases, text, terms).ifPresent(c -> replaced.put(c.getKey(), c.getValue()));
            }
        }
        return new ConditionsEdit(removed, replaced, termsOf(Args.list(args, "add"), aliases, text));
    }

    /** Позиция условия и его новая версия с другим значением и/или ключом; пусто, если ссылка на условие неверна или менять нечего. */
    private Optional<Map.Entry<Integer, Term>> changeOf(Map<?, ?> raw, List<ProjectKeyDto> keys, AliasMap<ProjectKeyDto> aliases, String text, List<Term> terms) {
        @SuppressWarnings("unchecked")
        Map<String, Object> change = (Map<String, Object>) raw;
        Optional<Integer> position = position(change.get("term"), terms.size());
        ProjectKeyDto newKey = aliases.resolve(change.get("key"));
        String newValue = Args.plain(change, "value");
        if (position.isEmpty() || newKey == null && newValue == null) {
            return Optional.empty();
        }
        Term old = terms.get(position.get());
        ProjectKeyDto key = newKey != null ? newKey : keys.stream().filter(k -> Objects.equals(k.getName(), old.getKeyName())).findFirst().orElse(null);
        String value = newValue != null ? newValue : old.getValue();
        if (key == null) {
            return Optional.of(Map.entry(position.get(), new Term(null, null, value, false)));
        }
        boolean keyChanged = !old.hasKey() || !Objects.equals(key.getName(), old.getKeyName());
        boolean named = KeyMention.isNamed(key.getLabel(), text);
        boolean guessed = keyChanged ? !named : old.isGuessed() && !named;
        return Optional.of(Map.entry(position.get(), new Term(key.getName(), key.getLabel(), cleanValue(key, value), guessed)));
    }

    private static Optional<Integer> position(Object termId, int size) {
        Matcher matcher = TERM_ID.matcher(termId == null ? "" : termId.toString().trim());
        if (!matcher.matches()) {
            return Optional.empty();
        }
        int position = Integer.parseInt(matcher.group(1)) - 1;
        return position >= 0 && position < size ? Optional.of(position) : Optional.empty();
    }

    private static Map<String, Object> termsSchema(AliasMap<ProjectKeyDto> aliases, String description) {
        Map<String, Object> term = Schemas.object(Map.of(
                "value", Schemas.string("Значение словами пользователя, без названия ключа"),
                "key", Schemas.oneOf(keyChoices(aliases), "Номер ключа, к которому относится значение, или unclear, если определить нельзя")), "value", "key");
        return Schemas.array(term, description);
    }

    private static List<String> keyChoices(AliasMap<ProjectKeyDto> aliases) {
        List<String> choices = new ArrayList<>(aliases.aliases());
        choices.add(Schemas.UNCLEAR);
        return choices;
    }

    private static List<Term> termsOf(List<?> items, AliasMap<ProjectKeyDto> aliases, String text) {
        List<Term> terms = new ArrayList<>();
        for (Object item : items) {
            if (!(item instanceof Map<?, ?> raw)) {
                continue;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> map = (Map<String, Object>) raw;
            String value = Args.plain(map, "value");
            if (value == null) {
                continue;
            }
            terms.add(term(value, aliases.resolve(map.get("key")), text));
        }
        return terms;
    }

    /** Ключ угадан, если в сообщении нет его названия (решает код, не модель). */
    private static Term term(String value, ProjectKeyDto key, String text) {
        if (key == null) {
            return new Term(null, null, value, false);
        }
        return new Term(key.getName(), key.getLabel(), cleanValue(key, value), !KeyMention.isNamed(key.getLabel(), text));
    }

    /**
     * Название ключа, которое модель оставила в значении («ТБ 54»), срезается; код значения справочного ключа («54») заменяется
     * подписью («Поволжский банк»), потому что у проектов значения лежат подписями.
     */
    private static String cleanValue(ProjectKeyDto key, String value) {
        String bare = KeyMention.withoutLeadingKeyName(key.getLabel(), value);
        List<ProjectKeyValueDto> knownValues = key.getValues() == null ? List.of() : key.getValues();
        return knownValues.stream()
                .filter(v -> v.getValue() != null && v.getValue().equalsIgnoreCase(bare) && v.getLabel() != null && !v.getLabel().isBlank())
                .map(ProjectKeyValueDto::getLabel).findFirst().orElse(bare);
    }
}
