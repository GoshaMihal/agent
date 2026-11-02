package ru.sbrf.cpri.agent.domain.model;

import lombok.Value;
import ru.sbrf.cpri.agent.enums.StepStatus;

/** Шаг сообщения для polling; {@code item} и {@code of} заполнены у шагов цикла. */
@Value
public class StepView {

    String name;
    StepStatus status;
    int attempt;
    Integer item;
    Integer of;
}
