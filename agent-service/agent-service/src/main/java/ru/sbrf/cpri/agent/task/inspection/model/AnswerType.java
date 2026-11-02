package ru.sbrf.cpri.agent.task.inspection.model;

import java.util.List;

/** Тип ответа шага. select без вариантов на практике не встречается и считается текстом. */
public enum AnswerType {
    SELECT, NUMBER, TEXT, DATE;

    public static AnswerType of(String raw, List<String> options) {
        if ("select".equals(raw)) {
            return options.isEmpty() ? TEXT : SELECT;
        }
        if ("number".equals(raw)) {
            return NUMBER;
        }
        if ("date".equals(raw)) {
            return DATE;
        }
        return TEXT;
    }

    /** Как тип называется в промптах модели. */
    public String label() {
        return switch (this) {
            case SELECT -> "выбор из вариантов";
            case NUMBER -> "число";
            case TEXT -> "текст";
            case DATE -> "дата";
        };
    }
}
