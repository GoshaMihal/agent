package ru.sbrf.cpri.agent.task.declarative;

/** Имена шагов, виды элементов цикла, негативных исходов и уточнений типовых задач. */
final class DeclarativeSteps {

    static final String EXTRACT_FIELDS = "extract_fields";
    static final String RESOLVE_FIELD = "resolve_field";
    static final String SETTLE_PENDING = "settle_pending";
    static final String FIELD_REPLY = "field_reply";
    static final String COMPOSE_RESULT = "compose_result";
    static final String ENTER_NEXT_STAGE = "enter_next_stage";
    static final String EXTRACT_PARAMS = "extract_params";
    static final String FETCH_DATA = "fetch_data";
    static final String COMPOSE_ANSWER = "compose_answer";

    /** Шаг платформы с этим именем (engine.PlatformStep) возвращает выбранный вопрос; пакет задач engine не видит. */
    static final String DETECT_INTENT = "detect_intent";

    /** Вид элемента цикла: одно названное пользователем значение поля. */
    static final String KIND_FIELD = "field";

    static final String VALUE_NOT_FOUND = "value_not_found";
    static final String VALUE_UNFIT = "value_unfit";
    static final String REQUEST_REJECTED = "request_rejected";

    static final String CHOOSE_OPTION = "CHOOSE_OPTION";
    static final String ASK_VALUE = "ASK_VALUE";

    /** Ключ в данных этапа: значения, которые ждут, пока станут известны поля, от которых они зависят. */
    static final String PENDING = "_pending";

    private DeclarativeSteps() {
    }

    /** Имя шага запроса действия: у каждого этапа свои запросы. */
    static String requestStep(String stageId, String requestName) {
        return stageId + "." + requestName;
    }
}
