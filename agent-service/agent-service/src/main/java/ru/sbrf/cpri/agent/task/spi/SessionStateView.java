package ru.sbrf.cpri.agent.task.spi;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import ru.sbrf.cpri.agent.domain.model.PendingQuestion;
import ru.sbrf.cpri.agent.enums.StageState;
import ru.sbrf.cpri.agent.util.JsonUtils;

/** Состояние сессии только для чтения: функции шагов не меняют его напрямую, а возвращают {@code statePatch}. */
public final class SessionStateView {

    private final String stage;
    private final StageState stageState;
    private final Map<String, Map<String, Object>> data;
    private final PendingQuestion pendingQuestion;

    public SessionStateView(String stage, StageState stageState, Map<String, Map<String, Object>> data, PendingQuestion pendingQuestion) {
        this.stage = stage;
        this.stageState = stageState;
        this.data = data == null ? Map.of() : data;
        this.pendingQuestion = pendingQuestion;
    }

    public String stage() {
        return stage;
    }

    public StageState stageState() {
        return stageState;
    }

    public Optional<PendingQuestion> pendingQuestion() {
        return Optional.ofNullable(pendingQuestion);
    }

    /** Данные этапа; пустая карта, если этап ещё ничего не сохранил. */
    public Map<String, Object> data(String stageId) {
        Map<String, Object> values = data.get(stageId);
        return values == null ? Map.of() : values;
    }

    public Object get(String stageId, String key) {
        return data(stageId).get(key);
    }

    public boolean has(String stageId, String key) {
        return data(stageId).get(key) != null;
    }

    public String string(String stageId, String key) {
        Object value = get(stageId, key);
        return value == null ? null : value.toString();
    }

    public int integer(String stageId, String key) {
        return get(stageId, key) instanceof Number n ? n.intValue() : 0;
    }

    /** Значение поля, преобразованное в тип {@code type}: например запись из json-карты. */
    public <T> T as(String stageId, String key, Class<T> type) {
        return JsonUtils.convert(get(stageId, key), type);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> map(String stageId, String key) {
        return get(stageId, key) instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
    }

    public List<?> list(String stageId, String key) {
        return get(stageId, key) instanceof List<?> l ? l : List.of();
    }
}
