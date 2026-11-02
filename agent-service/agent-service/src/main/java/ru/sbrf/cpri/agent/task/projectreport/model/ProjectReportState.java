package ru.sbrf.cpri.agent.task.projectreport.model;

import java.time.DateTimeException;
import java.time.LocalDate;
import ru.sbrf.cpri.agent.task.projectreport.ProjectReportSteps;
import ru.sbrf.cpri.agent.task.spi.SessionStateView;

/**
 * Состояние задачи «Отчёт по проектам»: понятые условия, дата и тип отчёта. Данные проектов в сессии не хранятся. Дата лежит строкой
 * {@code ГГГГ-ММ-ДД}, тип — кодом.
 */
public final class ProjectReportState {

    public static final String CONDITIONS = "conditions";
    public static final String REPORT_DATE = "reportDate";
    public static final String REPORT_TYPE = "reportType";

    private final SessionStateView view;

    public ProjectReportState(SessionStateView view) {
        this.view = view;
    }

    public Conditions conditions() {
        return Conditions.fromState(view.get(ProjectReportSteps.STAGE, CONDITIONS));
    }

    /** Названные дата и тип; не названные или не разобравшиеся из состояния — пусты. */
    public ReportParams reportParams() {
        return new ReportParams(date(view.get(ProjectReportSteps.STAGE, REPORT_DATE)), type(view.get(ProjectReportSteps.STAGE, REPORT_TYPE)));
    }

    private static LocalDate date(Object value) {
        try {
            return value == null ? null : LocalDate.parse(value.toString());
        } catch (DateTimeException e) {
            return null;
        }
    }

    private static ReportType type(Object value) {
        return value == null ? null : ReportType.fromText(value.toString()).orElse(null);
    }
}
