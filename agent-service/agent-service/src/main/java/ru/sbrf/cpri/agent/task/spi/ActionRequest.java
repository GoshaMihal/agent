package ru.sbrf.cpri.agent.task.spi;

import lombok.Value;

/** Один запрос действия: выполняется отдельным шагом, поэтому повтор после сбоя не затрагивает уже выполненные запросы. */
@Value
public class ActionRequest {

    String name;
    ActionCall call;
}
