package ru.sbrf.cpri.agent.task.spi;

import java.util.Map;
import lombok.Value;
import ru.sbrf.cpri.agent.util.Maps;

/** Элемент цикла: вид выбирает цепочку шагов, данные читают шаги цепочки. */
@Value
public class LoopItem {

    String kind;
    Map<String, Object> payload;

    public LoopItem(String kind, Map<String, Object> payload) {
        this.kind = kind;
        this.payload = Maps.copy(payload);
    }
}
