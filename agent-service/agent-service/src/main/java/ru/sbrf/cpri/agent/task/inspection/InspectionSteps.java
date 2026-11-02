package ru.sbrf.cpri.agent.task.inspection;

/** Имена шагов, виды элементов цикла и негативных исходов задачи обследования. */
public final class InspectionSteps {

    public static final String SELECT_INSPECTION = "select_inspection";
    public static final String LOAD_CATALOG = "load_catalog";
    public static final String STRUCTURE_SPLIT = "structure_split";
    public static final String RESOLVE_STEP = "resolve_step";
    public static final String RESOLVE_VALUE = "resolve_value";
    public static final String WRITE = "write";
    public static final String SUMMARIZE = "summarize";
    public static final String FINISH_INSPECTION = "finish_inspection";
    public static final String STEP_OPTIONS = "step_options";

    /** Вопрос задачи: какие варианты ответа у шага. */
    public static final String OPTIONS_QUESTION = "options";

    /** Вид элемента цикла: одна часть реплики «шаг + значение». */
    public static final String PART = "part";

    public static final String NO_INSPECTIONS = "no_inspections";
    public static final String INSPECTION_NOT_FOUND = "inspection_not_found";
    public static final String NOTHING_RECOGNIZED = "nothing_recognized";
    public static final String STEP_NOT_FOUND = "step_not_found";
    public static final String STEP_AMBIGUOUS = "step_ambiguous";
    public static final String VALUE_UNFIT = "value_unfit";

    private InspectionSteps() {
    }
}
