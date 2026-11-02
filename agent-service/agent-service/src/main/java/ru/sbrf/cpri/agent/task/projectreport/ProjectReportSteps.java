package ru.sbrf.cpri.agent.task.projectreport;

/** Имена этапа, шагов и негативных исходов задачи «Отчёт по проектам». */
public final class ProjectReportSteps {

    /** Единственный этап: условия отчёта, подтверждение и выполнение. Имя же — раздел состояния сессии. */
    public static final String STAGE = "conditions";

    public static final String MAP_CONDITIONS = "map_conditions";
    public static final String MAP_REPORT_PARAMS = "map_report_params";
    public static final String REPORT_REPLY = "report_reply";
    public static final String SELECT_PROJECTS = "select_projects";
    public static final String BUILD_REPORT = "build_report";

    /** По условиям не нашлось ни одного проекта. */
    public static final String PROJECTS_NOT_FOUND = "projects_not_found";
    /** Сводка за дату отчёта пуста: у найденных проектов нет проектов группы «Исполнение» нужного типа. */
    public static final String REPORT_EMPTY = "report_empty";

    private ProjectReportSteps() {
    }
}
