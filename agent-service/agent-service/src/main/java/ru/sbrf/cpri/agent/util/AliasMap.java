package ru.sbrf.cpri.agent.util;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Короткие номера (S1, S2, …) вместо длинных идентификаторов в промптах: модель переписывает uuid с ошибками. */
public final class AliasMap<T> {

    private final Map<String, T> byAlias = new LinkedHashMap<>();

    public AliasMap(String prefix, Collection<T> items) {
        int i = 1;
        for (T item : items) {
            byAlias.put(prefix + i++, item);
        }
    }

    public List<String> aliases() {
        return new ArrayList<>(byAlias.keySet());
    }

    public boolean isEmpty() {
        return byAlias.isEmpty();
    }

    /** Элемент по номеру, который вернула модель; null — номера нет в списке. */
    public T resolve(Object alias) {
        return alias == null ? null : byAlias.get(alias.toString().trim());
    }

    public String alias(T item) {
        return byAlias.entrySet().stream().filter(e -> e.getValue().equals(item)).map(Map.Entry::getKey).findFirst().orElse(null);
    }

    /** Строки «- S1 / описание» по порядку. */
    public String render(Function<T, String> describe) {
        StringBuilder sb = new StringBuilder();
        byAlias.forEach((alias, item) -> sb.append("- ").append(alias).append(" / ").append(describe.apply(item)).append('\n'));
        return sb.toString();
    }

    public Map<String, T> asMap() {
        return Map.copyOf(byAlias);
    }
}
