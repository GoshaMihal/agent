package ru.sbrf.cpri.agent.task.projectreport.model;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Какие проекты подходят под условия. Чистая функция: решает код, модель участвует только в подборе значений для термов. */
public final class ConditionEvaluator {

    private ConditionEvaluator() {
    }

    /**
     * Проект подходит, если выполнен хотя бы один терм. Терм выполнен, когда среди значений проекта по ключу терма есть хоть одно
     * из {@code accepted} этого терма; терм без ключа и без подобранных значений не выполняется никогда.
     *
     * @param valuesByProject id проекта → имя ключа → значения проекта по этому ключу
     * @param accepted        терм → значения ключа, которые пользователь имел в виду
     * @return id подходящих проектов в порядке {@code valuesByProject}
     */
    public static List<String> matching(Conditions conditions, Map<String, Map<String, List<String>>> valuesByProject, Map<Term, Set<String>> accepted) {
        return valuesByProject.entrySet().stream().filter(project -> conditions.getTerms().stream().anyMatch(term -> fulfilled(term, project.getValue(), accepted)))
                .map(Map.Entry::getKey).toList();
    }

    private static boolean fulfilled(Term term, Map<String, List<String>> projectValues, Map<Term, Set<String>> accepted) {
        if (!term.hasKey()) {
            return false;
        }
        Set<String> wanted = accepted.getOrDefault(term, Set.of());
        return projectValues.getOrDefault(term.getKeyName(), List.of()).stream().anyMatch(wanted::contains);
    }
}
