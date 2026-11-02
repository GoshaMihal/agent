package ru.sbrf.cpri.agent.task.declarative;

import lombok.Value;

/** Значение, которое записало это сообщение: для ответа пользователю. {@code early} — значение поля будущего этапа. */
@Value
class RecordedValue {

    String fieldDescription;
    String label;
    String stageTitle;
    boolean early;
}
