package ru.sbrf.cpri.agent.task.projectreport.steps;

import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.projectreport.ProjectReportStep;
import ru.sbrf.cpri.agent.task.projectreport.ProjectReportSteps;
import ru.sbrf.cpri.agent.task.projectreport.llm.ReportParamsParser;
import ru.sbrf.cpri.agent.task.projectreport.model.ParsedReportParams;
import ru.sbrf.cpri.agent.task.projectreport.model.ProjectReportState;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportParams;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/**
 * Дата и тип отчёта из сообщения. Названное заменяет прежнее («нет, на 1 июля» меняет только дату), не названное остаётся. Что
 * изменилось и что не поняли, шаг сообщает данными исхода; ответ собирает {@code report_reply}. Только чтение.
 */
@Component
@RequiredArgsConstructor
public class MapReportParamsStep implements ProjectReportStep {

    public static final String DATE_CHANGED = "dateChanged";
    public static final String TYPE_CHANGED = "typeChanged";
    public static final String UNCLEAR_DATE = "unclearDate";
    public static final String UNCLEAR_TYPE = "unclearType";

    private final ReportParamsParser parser;

    @Override
    public String name() {
        return ProjectReportSteps.MAP_REPORT_PARAMS;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        ReportParams previous = new ProjectReportState(ctx.getState()).reportParams();
        ParsedReportParams parsed = parser.parse(ctx.getText());
        Map<String, Object> data = new HashMap<>();
        Map<String, Object> patch = new HashMap<>();
        if (parsed.getDate() != null && !parsed.getDate().equals(previous.getReportDate())) {
            patch.put(ProjectReportState.REPORT_DATE, parsed.getDate().toString());
            data.put(DATE_CHANGED, true);
        }
        if (parsed.getType() != null && parsed.getType() != previous.getType()) {
            patch.put(ProjectReportState.REPORT_TYPE, parsed.getType().getCode());
            data.put(TYPE_CHANGED, true);
        }
        if (parsed.getUnclearDate() != null) {
            data.put(UNCLEAR_DATE, parsed.getUnclearDate());
        }
        if (parsed.getUnclearType() != null) {
            data.put(UNCLEAR_TYPE, parsed.getUnclearType());
        }
        return StepOutcome.ok(data, patch);
    }
}
