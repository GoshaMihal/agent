package ru.sbrf.cpri.agent.task.spi;

import java.util.List;
import java.util.Map;
import lombok.Value;

/**
 * Шаг выполнен. {@code data} видят следующие шаги сообщения ({@code reply} и {@code options} попадают в ответ),
 * {@code items} — элементы цикла (шаг-разбиение), {@code statePatch} — изменение состояния задачи.
 * В {@code statePatch} ключ без «/» относится к текущему этапу, ключ «этап/поле» — к указанному этапу,
 * значение null удаляет поле.
 */
@Value
public class OkStepOutcome implements StepOutcome {

    Map<String, Object> data;
    List<LoopItem> items;
    Map<String, Object> statePatch;

    public OkStepOutcome(Map<String, Object> data, List<LoopItem> items, Map<String, Object> statePatch) {
        this.data = data == null ? Map.of() : data;
        this.items = items == null ? List.of() : items;
        this.statePatch = statePatch == null ? Map.of() : statePatch;
    }
}
