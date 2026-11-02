package ru.sbrf.cpri.agent.task.declarative;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import ru.sbrf.cpri.agent.domain.model.LlmCall;
import ru.sbrf.cpri.agent.domain.model.OptionView;
import ru.sbrf.cpri.agent.service.client.LlmGateway;
import ru.sbrf.cpri.agent.task.spi.CollectedValues;
import ru.sbrf.cpri.agent.task.spi.FieldDefinition;
import ru.sbrf.cpri.agent.task.spi.FieldValue;
import ru.sbrf.cpri.agent.enums.FieldType;
import ru.sbrf.cpri.agent.util.AliasMap;
import ru.sbrf.cpri.agent.util.Args;
import ru.sbrf.cpri.agent.util.Numbers;
import ru.sbrf.cpri.agent.util.Schemas;

/**
 * Проверяет значение поля, которое назвал пользователь. Поле с вариантами: сначала точное совпадение с идентификатором или
 * подписью, затем сопоставление моделью (функция match_option). Числовое поле: число. Иначе значение принимается как есть.
 */
final class FieldResolver {

    static final String FUNCTION = "match_option";
    private static final String NONE = "none";

    private final LlmGateway llm;

    FieldResolver(LlmGateway llm) {
        this.llm = llm;
    }

    Resolution resolve(FieldDefinition field, String raw, CollectedValues collected) {
        if (field.hasOptions()) {
            return resolveOption(field, raw, collected);
        }
        if (field.getType() == FieldType.NUMBER) {
            return Numbers.parse(raw).map(n -> Resolution.resolved(FieldValue.plain(n))).orElseGet(Resolution::unfit);
        }
        return Resolution.resolved(FieldValue.plain(raw.trim()));
    }

    private Resolution resolveOption(FieldDefinition field, String raw, CollectedValues collected) {
        List<OptionView> options = field.getOptionsSource().options(collected);
        Optional<OptionView> exact = exact(options, raw);
        if (exact.isPresent()) {
            return Resolution.resolved(toValue(exact.get()));
        }
        if (options.isEmpty()) {
            return Resolution.notFound(options);
        }
        AliasMap<OptionView> aliases = new AliasMap<>("O", options);
        List<String> values = aliases.aliases();
        values.add(NONE);
        Map<String, Object> args = llm.call(LlmCall.of(prompt(field, raw, aliases), raw, Schemas.function(FUNCTION,
                "Выбирает вариант, который имел в виду пользователь", Map.of("option", Schemas.oneOf(values, "Номер варианта или none")), "option")));
        OptionView chosen = aliases.resolve(Args.text(args, "option"));
        return chosen == null ? Resolution.notFound(options) : Resolution.resolved(toValue(chosen));
    }

    /** Точное совпадение с идентификатором или подписью варианта без учёта регистра, пробелов по краям и «ё». */
    static Optional<OptionView> exact(List<OptionView> options, String raw) {
        String wanted = normalize(raw);
        return options.stream().filter(o -> normalize(o.getId()).equals(wanted) || normalize(o.getLabel()).equals(wanted)).findFirst();
    }

    private static FieldValue toValue(OptionView option) {
        return FieldValue.of(option.getId(), option.getLabel());
    }

    static String normalize(String text) {
        return text == null ? "" : text.trim().toLowerCase(Locale.ROOT).replace('ё', 'е').replaceAll("\\s+", " ");
    }

    private static String prompt(FieldDefinition field, String raw, AliasMap<OptionView> aliases) {
        return "Пользователь назвал значение поля «" + field.getDescription() + "»: «" + raw + "».\nВарианты (номер / название):\n"
                + aliases.render(OptionView::getLabel)
                + "Выбери вариант, который он имел в виду. Если ни один не подходит — верни " + NONE + ". Ничего не выдумывай.";
    }
}
