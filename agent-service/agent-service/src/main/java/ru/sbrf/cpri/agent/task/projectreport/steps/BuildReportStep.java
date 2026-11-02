package ru.sbrf.cpri.agent.task.projectreport.steps;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.client.dto.AggregationTbDto;
import ru.sbrf.cpri.agent.service.client.ProjectsClientService;
import ru.sbrf.cpri.agent.task.projectreport.ProjectReportStep;
import ru.sbrf.cpri.agent.task.projectreport.ProjectReportSteps;
import ru.sbrf.cpri.agent.task.projectreport.model.Conditions;
import ru.sbrf.cpri.agent.task.projectreport.model.ProjectReportState;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportParams;
import ru.sbrf.cpri.agent.task.projectreport.report.AggregationMarkdown;
import ru.sbrf.cpri.agent.task.spi.ReplyData;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/**
 * Выполнение, шаг 2: сводка project-service по ТБ и ГОСБ на дату отчёта для типа отчёта по найденным проектам (без условий — по
 * всем) и таблица в markdown. Пустая сводка — негативный исход, этап остаётся открытым. Только чтение.
 */
@Component
@RequiredArgsConstructor
public class BuildReportStep implements ProjectReportStep {

    private final ProjectsClientService projects;

    @Override
    public String name() {
        return ProjectReportSteps.BUILD_REPORT;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        Map<String, Object> selected = ctx.getResults().data(ProjectReportSteps.SELECT_PROJECTS, -1);
        List<String> projectIds = strings(selected.get("projectIds"));
        ProjectReportState state = new ProjectReportState(ctx.getState());
        Conditions conditions = state.conditions();
        ReportParams params = state.reportParams();
        List<AggregationTbDto> rows = projects.aggregationStatuses(projectIds, params.reportDateMillis(), params.getType().getCode());
        if (rows.stream().allMatch(row -> row.getPlan() == null || row.getPlan() == 0)) {
            return StepOutcome.negative(ProjectReportSteps.REPORT_EMPTY, Map.of());
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put(ReplyData.REPLY, AggregationMarkdown.render(conditions, params, rows, matchesOf(selected), strings(selected.get("unmatched"))));
        if (!projectIds.isEmpty()) {
            // Клиенту нужны проекты, по которым строился отчёт (например, показать просроченные); без фильтра отчёт по всем проектам, ключа нет.
            data.put(ReplyData.PAYLOAD, Map.of("projectIds", projectIds));
        }
        return StepOutcome.ok(data);
    }

    private static List<String> strings(Object value) {
        return value instanceof List<?> list ? list.stream().map(String::valueOf).toList() : List.of();
    }

    /** Что шаг подбора проектов сопоставил по смыслу: условие → значения проектов. */
    private static Map<String, List<String>> matchesOf(Map<String, Object> selected) {
        Map<String, List<String>> matches = new LinkedHashMap<>();
        if (selected.get("matched") instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> map && map.get("term") != null) {
                    matches.put(String.valueOf(map.get("term")), strings(map.get("values")));
                }
            }
        }
        return matches;
    }
}
