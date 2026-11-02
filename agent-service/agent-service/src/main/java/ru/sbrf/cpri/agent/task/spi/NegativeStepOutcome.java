package ru.sbrf.cpri.agent.task.spi;

import java.util.Map;
import lombok.Value;

/** Бизнес-сценарий, при котором повтор не поможет: шаг не повторяется, а переключает на ветвь разработчика. */
@Value
public class NegativeStepOutcome implements StepOutcome {

    String kind;
    Map<String, Object> payload;

    public NegativeStepOutcome(String kind, Map<String, Object> payload) {
        this.kind = kind;
        this.payload = payload == null ? Map.of() : payload;
    }
}
