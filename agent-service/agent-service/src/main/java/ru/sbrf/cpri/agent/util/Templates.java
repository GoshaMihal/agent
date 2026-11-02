package ru.sbrf.cpri.agent.util;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Шаблоны сообщений декларативных задач: {@code {поле}} и {@code {запрос.ключ}}. */
public final class Templates {

    /** Что подставляется вместо значения, которого нет. */
    public static final String MISSING = "—";

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([^{}]+)}");

    private Templates() {
    }

    public static String render(String template, Function<String, String> lookup) {
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            String value = lookup.apply(matcher.group(1));
            matcher.appendReplacement(out, Matcher.quoteReplacement(value == null ? MISSING : value));
        }
        return matcher.appendTail(out).toString();
    }

    public static Set<String> placeholders(String template) {
        Set<String> names = new LinkedHashSet<>();
        if (template != null) {
            Matcher matcher = PLACEHOLDER.matcher(template);
            while (matcher.find()) {
                names.add(matcher.group(1));
            }
        }
        return names;
    }
}
