package ru.sbrf.cpri.agent.task.spi;

import java.util.Map;
import lombok.Value;
import ru.sbrf.cpri.agent.util.Maps;

/** Что получает источник данных вопроса: собранные значения, аргументы вопроса и пользователь. */
@Value
public class QuestionContext {

    CollectedValues values;
    Map<String, Object> params;
    String userId;

    public QuestionContext(CollectedValues values, Map<String, Object> params, String userId) {
        this.values = values == null ? CollectedValues.empty() : values;
        this.params = Maps.copy(params);
        this.userId = userId;
    }
}
