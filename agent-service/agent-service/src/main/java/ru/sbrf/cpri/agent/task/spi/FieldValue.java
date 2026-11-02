package ru.sbrf.cpri.agent.task.spi;

import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Value;

/**
 * Значение поля. У поля с вариантами {@code id} — идентификатор варианта (его получает запрос в основной сервис), {@code label} —
 * то, что видит пользователь. У обычного поля оба равны введённому тексту.
 */
@Value
public class FieldValue {

    String id;
    String label;

    public static FieldValue of(String id, String label) {
        return new FieldValue(id, label);
    }

    public static FieldValue plain(String text) {
        return new FieldValue(text, text);
    }

    /** Вид, в котором значение лежит в состоянии сессии. */
    public Map<String, Object> toState() {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("id", id);
        state.put("label", label);
        return state;
    }

    /** Значение из состояния сессии; null, если там не значение поля. */
    public static FieldValue fromState(Object raw) {
        if (!(raw instanceof Map<?, ?> map) || map.get("id") == null) {
            return null;
        }
        Object label = map.get("label");
        return new FieldValue(map.get("id").toString(), label == null ? map.get("id").toString() : label.toString());
    }
}
