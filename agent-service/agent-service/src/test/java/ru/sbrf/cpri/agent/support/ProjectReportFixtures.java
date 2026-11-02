package ru.sbrf.cpri.agent.support;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import ru.sbrf.cpri.agent.enums.StageState;
import ru.sbrf.cpri.agent.task.projectreport.model.Conditions;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportParams;
import ru.sbrf.cpri.agent.task.spi.SessionStateView;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepResults;

/** Состояние и контекст шагов сценария «Отчёт по проектам» для модульных тестов. */
public final class ProjectReportFixtures {

    public static final String STAGE = "conditions";

    private ProjectReportFixtures() {
    }

    /** Дата отчёта, которая во всех тестах уже названа. */
    public static final LocalDate REPORT_DATE = LocalDate.of(2026, 6, 30);

    /** Состояние сессии, в котором уже поняты эти условия, а дата и тип не названы. */
    public static SessionStateView view(Conditions conditions) {
        return view(conditions, ReportParams.empty());
    }

    /** Состояние сессии, в котором уже поняты эти условия, дата и тип. */
    public static SessionStateView view(Conditions conditions, ReportParams params) {
        Map<String, Object> stage = new HashMap<>();
        if (!conditions.isEmpty()) {
            stage.put("conditions", conditions.toState());
        }
        if (params.hasDate()) {
            stage.put("reportDate", params.getReportDate().toString());
        }
        if (params.hasType()) {
            stage.put("reportType", params.getType().getCode());
        }
        return new SessionStateView(STAGE, StageState.ACTIVE, stage.isEmpty() ? Map.of() : Map.of(STAGE, stage), null);
    }

    public static StepContext ctx(String text, SessionStateView state, StepResults results) {
        return new StepContext(UUID.randomUUID(), UUID.randomUUID(), "u", "PROJECT_REPORT", STAGE, StageState.ACTIVE, 0, -1, 1, "key-1", text, state, results, null);
    }

    public static StepContext ctx(String text, Conditions conditions) {
        return ctx(text, view(conditions), StepResults.empty());
    }

    public static StepContext ctx(String text, Conditions conditions, ReportParams params) {
        return ctx(text, view(conditions, params), StepResults.empty());
    }
}
