package ru.sbrf.cpri.agent.task.inspection.model;

import java.util.List;
import lombok.Value;
import ru.sbrf.cpri.agent.util.Numbers;

/** Шаг обследования. Формулировки шагов внутри группы уникальны — шаг узнаётся по группе и вопросу. */
@Value
public class Step {

    String id;
    String groupId;
    String groupName;
    String question;
    AnswerType type;
    String unit;
    List<String> options;

    public Step(String id, String groupId, String groupName, String question, AnswerType type, String unit, List<String> options) {
        this.id = id;
        this.groupId = groupId;
        this.groupName = groupName;
        this.question = question;
        this.type = type;
        this.unit = unit;
        this.options = options == null ? List.of() : List.copyOf(options);
    }

    /** Можно ли записать значение: select — ровно один из вариантов, number — число. Последний рубеж перед записью. */
    public boolean accepts(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        return switch (type) {
            case SELECT -> options.contains(value);
            case NUMBER -> Numbers.parse(value).isPresent();
            case TEXT, DATE -> true;
        };
    }
}
