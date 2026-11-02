package ru.sbrf.cpri.agent.task.projectreport.model;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.Value;
import ru.sbrf.cpri.agent.util.JsonUtils;

/**
 * Условия отчёта: список значений ключей проектов. Подходит проект, у которого совпало хотя бы одно значение любого ключа, поэтому
 * «и», «или» и запятая в реплике пользователя ничем не отличаются, а два значения одного ключа («Самара и Казань») дают проекты обоих
 * городов. Лежат в состоянии сессии; значения проектов в состояние не попадают.
 */
@Value
public class Conditions {

    private static final TypeReference<List<Object>> RAW = new TypeReference<>() {
    };
    private static final TypeReference<List<Term>> TERMS = new TypeReference<>() {
    };
    private static final TypeReference<List<Map<String, Object>>> AS_MAPS = new TypeReference<>() {
    };

    List<Term> terms;

    /** Одно и то же значение одного ключа («Самара» и «самара») остаётся одним условием. */
    public Conditions(List<Term> terms) {
        List<Term> unique = new ArrayList<>();
        for (Term term : terms) {
            if (unique.stream().noneMatch(t -> sameKeyAndValue(t, term))) {
                unique.add(term);
            }
        }
        this.terms = List.copyOf(unique);
    }

    public static Conditions empty() {
        return new Conditions(List.of());
    }

    /**
     * Условия из значения, сохранённого в состоянии; пустые, если значения нет или оно не разбирается. Прежний формат, где условия
     * лежали группами, разворачивается в плоский список: начатые в нём сессии продолжают работать.
     */
    public static Conditions fromState(Object value) {
        if (value == null) {
            return empty();
        }
        try {
            List<Term> parsed = new ArrayList<>();
            for (Object item : JsonUtils.convert(value, RAW)) {
                parsed.addAll(item instanceof List<?> group ? JsonUtils.convert(group, TERMS) : List.of(JsonUtils.convert(item, Term.class)));
            }
            return new Conditions(parsed);
        } catch (IllegalArgumentException | NullPointerException e) {
            return empty();
        }
    }

    /** Значение для сохранения в состоянии. */
    public List<Map<String, Object>> toState() {
        return JsonUtils.convert(terms, AS_MAPS);
    }

    public boolean isEmpty() {
        return terms.isEmpty();
    }

    /** Имена ключей, по которым надо искать, без повторов и в порядке появления; термы без ключа не входят. */
    public List<String> keyNames() {
        Set<String> names = new LinkedHashSet<>();
        terms.stream().filter(Term::hasKey).forEach(t -> names.add(t.getKeyName()));
        return new ArrayList<>(names);
    }

    public List<Term> unresolved() {
        return terms.stream().filter(t -> !t.hasKey()).toList();
    }

    public boolean hasUnresolved() {
        return terms.stream().anyMatch(t -> !t.hasKey());
    }

    private static boolean sameKeyAndValue(Term first, Term second) {
        return Objects.equals(first.getKeyName(), second.getKeyName()) && first.getValue().toLowerCase(Locale.ROOT).equals(second.getValue().toLowerCase(Locale.ROOT));
    }
}
