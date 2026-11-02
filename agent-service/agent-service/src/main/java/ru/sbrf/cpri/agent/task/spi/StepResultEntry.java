package ru.sbrf.cpri.agent.task.spi;

import lombok.Value;

/** Выполненный шаг: имя, номер элемента цикла (-1 вне цикла) и исход. */
@Value
public class StepResultEntry {

    String stepName;
    int itemIndex;
    StepOutcome outcome;
}
