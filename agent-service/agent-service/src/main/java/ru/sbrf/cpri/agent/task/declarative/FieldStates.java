package ru.sbrf.cpri.agent.task.declarative;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ru.sbrf.cpri.agent.task.spi.CollectedValues;
import ru.sbrf.cpri.agent.task.spi.FieldDefinition;
import ru.sbrf.cpri.agent.task.spi.FieldValue;
import ru.sbrf.cpri.agent.task.spi.SessionStateView;
import ru.sbrf.cpri.agent.task.spi.StageSpec;

/**
 * Состояние типовой задачи в {@code session_state.data}: этап → поле → значение ({@code id}, {@code label}). Значения, которые
 * ещё нельзя проверить, лежат за своим этапом в {@link DeclarativeSteps#PENDING}: поле → введённый текст.
 */
final class FieldStates {

    private FieldStates() {
    }

    static CollectedValues collected(SpecIndex index, SessionStateView state) {
        Map<String, FieldValue> values = new LinkedHashMap<>();
        for (StageSpec stage : index.stages()) {
            for (FieldDefinition field : stage.getFields()) {
                FieldValue value = FieldValue.fromState(state.get(stage.getId(), field.getName()));
                if (value != null) {
                    values.put(field.getName(), value);
                }
            }
        }
        return new CollectedValues(values);
    }

    static Map<String, String> pending(SessionStateView state, String stageId) {
        Map<String, String> pending = new LinkedHashMap<>();
        state.map(stageId, DeclarativeSteps.PENDING).forEach((field, raw) -> pending.put(field, String.valueOf(raw)));
        return pending;
    }

    /** Обязательные поля этапа, которые ещё не заполнены, в порядке зависимостей. */
    static List<FieldDefinition> missing(SpecIndex index, StageSpec stage, CollectedValues values) {
        return index.dependencyOrder(stage.getFields().stream().filter(f -> f.isRequired() && !values.has(f.getName())).toList());
    }

    static boolean dependenciesKnown(FieldDefinition field, CollectedValues values) {
        return values.names().containsAll(field.getDependsOn());
    }

    /** Ключ изменения состояния для поля указанного этапа. */
    static String key(String stageId, String field) {
        return stageId + "/" + field;
    }

    /** Изменение состояния: значение поля, а если оно сменило прежнее — очистка полей, которые от него зависят. */
    static Map<String, Object> write(SpecIndex index, CollectedValues current, FieldDefinition field, FieldValue value) {
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put(key(index.stageOf(field.getName()).getId(), field.getName()), value.toState());
        FieldValue old = current.get(field.getName());
        if (old != null && !old.getId().equals(value.getId())) {
            for (String dependent : index.dependents(field.getName())) {
                if (current.has(dependent)) {
                    patch.put(key(index.stageOf(dependent).getId(), dependent), null);
                }
            }
        }
        return patch;
    }

    /** Изменение состояния для списка ожидающих значений этапа; пустой список удаляет ключ. */
    static Map<String, Object> pendingPatch(String stageId, Map<String, String> pending) {
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put(key(stageId, DeclarativeSteps.PENDING), pending.isEmpty() ? null : new LinkedHashMap<>(pending));
        return patch;
    }
}
