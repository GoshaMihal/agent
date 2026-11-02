package ru.sbrf.cpri.agent.engine.impl;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ru.sbrf.cpri.agent.task.spi.OkStepOutcome;
import ru.sbrf.cpri.agent.task.spi.ReplyData;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;
import ru.sbrf.cpri.agent.util.Maps;

/** Дополнительные поля ответа сообщения: собираются из {@link ReplyData#PAYLOAD} данных его шагов и дополняются полями ветви. */
final class ReplyPayload {

    private ReplyPayload() {
    }

    /** Карты {@code payload} успешных шагов в порядке выполнения; при одинаковом ключе побеждает более поздний шаг. */
    static Map<String, Object> collect(List<StepOutcome> outcomes) {
        Map<String, Object> payload = new LinkedHashMap<>();
        for (StepOutcome outcome : outcomes) {
            if (outcome instanceof OkStepOutcome ok && ok.getData().get(ReplyData.PAYLOAD) instanceof Map<?, ?> fields) {
                fields.forEach((key, value) -> payload.put(String.valueOf(key), value));
            }
        }
        return Maps.copy(payload);
    }

    /** Поля ветви негативного исхода поверх полей шагов. */
    static Map<String, Object> withBranch(Map<String, Object> steps, Map<String, Object> branch) {
        Map<String, Object> merged = new LinkedHashMap<>(steps);
        merged.putAll(branch);
        return Maps.copy(merged);
    }
}
