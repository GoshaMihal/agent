package ru.sbrf.cpri.agent.task.projectreport.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Value;

/**
 * Поправка условий: только то, что сообщение меняет. Условия нумеруются по порядку (с 0); всё, что поправка не назвала, остаётся
 * как было. Поэтому ошибка или забывчивость модели не стирает чужие условия: потерять их можно лишь явно.
 */
@Value
public class ConditionsEdit {

    Set<Integer> removed;
    Map<Integer, Term> replaced;
    List<Term> added;

    public ConditionsEdit(Set<Integer> removed, Map<Integer, Term> replaced, List<Term> added) {
        this.removed = Set.copyOf(removed);
        this.replaced = Map.copyOf(replaced);
        this.added = List.copyOf(added);
    }

    public boolean isEmpty() {
        return removed.isEmpty() && replaced.isEmpty() && added.isEmpty();
    }

    public Conditions applyTo(Conditions base) {
        List<Term> result = new ArrayList<>();
        List<Term> current = base.getTerms();
        for (int position = 0; position < current.size(); position++) {
            if (!removed.contains(position)) {
                result.add(replaced.getOrDefault(position, current.get(position)));
            }
        }
        result.addAll(added);
        return new Conditions(result);
    }
}
