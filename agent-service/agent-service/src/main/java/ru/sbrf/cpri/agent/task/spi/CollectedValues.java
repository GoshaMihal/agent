package ru.sbrf.cpri.agent.task.spi;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.Value;
import ru.sbrf.cpri.agent.util.Numbers;

/** Значения полей, собранные к этому моменту по всем этапам задачи. Имя поля уникально в пределах задачи. */
@Value
public class CollectedValues {

    Map<String, FieldValue> values;

    public CollectedValues(Map<String, FieldValue> values) {
        this.values = values == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    public static CollectedValues empty() {
        return new CollectedValues(Map.of());
    }

    public boolean has(String field) {
        return values.containsKey(field);
    }

    public FieldValue get(String field) {
        return values.get(field);
    }

    /** Идентификатор варианта или введённый текст; null, если поле не заполнено. */
    public String value(String field) {
        FieldValue value = values.get(field);
        return value == null ? null : value.getId();
    }

    /** Текст для пользователя; null, если поле не заполнено. */
    public String label(String field) {
        FieldValue value = values.get(field);
        return value == null ? null : value.getLabel();
    }

    public Optional<BigDecimal> number(String field) {
        return Numbers.parse(value(field)).map(BigDecimal::new);
    }

    public Set<String> names() {
        return values.keySet();
    }

    /** Копия с добавленным или заменённым значением поля. */
    public CollectedValues with(String field, FieldValue value) {
        Map<String, FieldValue> copy = new LinkedHashMap<>(values);
        copy.put(field, value);
        return new CollectedValues(copy);
    }
}
