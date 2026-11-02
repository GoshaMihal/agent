package ru.sbrf.cpri.agent.task.projectreport.steps;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.client.dto.ProjectInfoDto;
import ru.sbrf.cpri.agent.client.dto.ProjectInfoKeyDto;
import ru.sbrf.cpri.agent.service.client.ProjectsClientService;
import ru.sbrf.cpri.agent.task.projectreport.ProjectReportStep;
import ru.sbrf.cpri.agent.task.projectreport.ProjectReportSteps;
import ru.sbrf.cpri.agent.task.projectreport.llm.KeyValueMatcher;
import ru.sbrf.cpri.agent.task.projectreport.model.ConditionEvaluator;
import ru.sbrf.cpri.agent.task.projectreport.model.Conditions;
import ru.sbrf.cpri.agent.task.projectreport.model.ProjectReportState;
import ru.sbrf.cpri.agent.task.projectreport.model.Term;
import ru.sbrf.cpri.agent.task.projectreport.report.ConditionsText;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/**
 * Выполнение, шаг 1: проекты, подходящие под условия. Значения нужных ключей берутся у project-service (/info); какие из них
 * имел в виду пользователь («Питер» — «Санкт-Петербург»), подбирает модель по уникальным значениям ключа, а проекты с совпавшим
 * хотя бы одним значением отбирает код. Без условий проекты не отбираются: сводка пойдёт по всем. Ничего не нашлось — негативный
 * исход, этап остаётся открытым и условия можно поправить. Только чтение.
 */
@Component
@RequiredArgsConstructor
public class SelectProjectsStep implements ProjectReportStep {

    private final ProjectsClientService projects;
    private final KeyValueMatcher matcher;

    @Override
    public String name() {
        return ProjectReportSteps.SELECT_PROJECTS;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        Conditions conditions = new ProjectReportState(ctx.getState()).conditions();
        if (conditions.isEmpty()) {
            return StepOutcome.ok(Map.of("matched", List.of(), "unmatched", List.of()));
        }
        if (conditions.keyNames().isEmpty()) {
            return notFound(List.of());
        }
        Map<String, Map<String, List<String>>> valuesByProject = new LinkedHashMap<>();
        Map<String, Set<String>> realValues = new LinkedHashMap<>();
        for (ProjectInfoDto project : projects.info(conditions.keyNames())) {
            valuesByProject.put(project.getId(), valuesOf(project, realValues));
        }
        Map<String, Set<String>> matchedByWording = new LinkedHashMap<>();
        Map<Term, Set<String>> accepted = new LinkedHashMap<>();
        for (Term term : conditions.getTerms()) {
            if (term.hasKey()) {
                accepted.put(term, matchedByWording.computeIfAbsent(wording(term), w -> matcher.match(term, realValues.getOrDefault(term.getKeyName(), Set.of()))));
            }
        }
        List<String> ids = ConditionEvaluator.matching(conditions, valuesByProject, accepted);
        if (ids.isEmpty()) {
            return notFound(unmatched(accepted));
        }
        return StepOutcome.ok(Map.of("projectIds", ids, "matched", matchedBySense(accepted), "unmatched", unmatched(accepted)));
    }

    /** Условия, у которых не нашлось ни одного значения у проектов: проекты найдены по другим, и это слово пользователя ничего не дало. */
    private static List<String> unmatched(Map<Term, Set<String>> accepted) {
        return accepted.entrySet().stream().filter(e -> e.getValue().isEmpty()).map(e -> ConditionsText.term(e.getKey())).distinct().toList();
    }

    /** Условия, у которых подобраны значения не дословно: их покажет отчёт. Дословные совпадения не объясняются. */
    private static List<Map<String, Object>> matchedBySense(Map<Term, Set<String>> accepted) {
        List<Map<String, Object>> matched = new ArrayList<>();
        accepted.forEach((term, values) -> {
            List<String> other = values.stream().filter(v -> !v.trim().equalsIgnoreCase(term.getValue().trim())).toList();
            if (!other.isEmpty() && matched.stream().noneMatch(m -> m.get("term").equals(ConditionsText.term(term)))) {
                matched.add(Map.of("term", ConditionsText.term(term), "values", other));
            }
        });
        return matched;
    }

    /** Одно и то же значение одного ключа в разных группах спрашивается у модели один раз. */
    private static String wording(Term term) {
        return term.getKeyName() + '\u0000' + term.getValue().trim().toLowerCase(Locale.ROOT);
    }

    private static Map<String, List<String>> valuesOf(ProjectInfoDto project, Map<String, Set<String>> realValues) {
        Map<String, List<String>> values = new LinkedHashMap<>();
        List<ProjectInfoKeyDto> keys = project.getProjectInfo() == null ? List.of() : project.getProjectInfo();
        for (ProjectInfoKeyDto key : keys) {
            List<String> rawValues = key.getValues() == null ? List.of() : key.getValues();
            List<String> texts = rawValues.stream().filter(v -> v != null && !v.isBlank()).map(String::trim).toList();
            values.computeIfAbsent(key.getName(), n -> new ArrayList<>()).addAll(texts);
            realValues.computeIfAbsent(key.getName(), n -> new LinkedHashSet<>()).addAll(texts);
        }
        return values;
    }

    private static StepOutcome notFound(List<String> missing) {
        return StepOutcome.negative(ProjectReportSteps.PROJECTS_NOT_FOUND, Map.of("missing", missing));
    }
}
