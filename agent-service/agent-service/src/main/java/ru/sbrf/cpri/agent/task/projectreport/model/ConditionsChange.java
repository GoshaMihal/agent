package ru.sbrf.cpri.agent.task.projectreport.model;

import java.util.Map;

/** Что сообщение сделало с условиями: от этого зависит, что ответит шаг, собирающий ответ. */
public enum ConditionsChange {

    /** Условия появились или изменились. */
    CHANGED,
    /** Сообщение условий не коснулось. */
    UNCHANGED,
    /** Все условия убраны. */
    CLEARED,
    /** У project-service нет ключей, понимать условия не к чему. */
    NO_KEYS;

    /** Ключ в данных исхода шага. */
    public static final String DATA_KEY = "conditionsChange";

    public static ConditionsChange of(Map<String, Object> data) {
        Object value = data.get(DATA_KEY);
        for (ConditionsChange change : values()) {
            if (change.name().equals(value)) {
                return change;
            }
        }
        return UNCHANGED;
    }
}
