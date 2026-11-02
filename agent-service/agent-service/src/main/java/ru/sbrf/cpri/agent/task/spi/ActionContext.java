package ru.sbrf.cpri.agent.task.spi;

import java.util.Map;
import lombok.Value;
import ru.sbrf.cpri.agent.util.Maps;

/**
 * Что получает запрос действия этапа: собранные данные, ответы предыдущих запросов этого действия (имя запроса → ответ),
 * пользователь и ключ идемпотентности. Повтор после сбоя выполняет запрос целиком с тем же ключом.
 */
@Value
public class ActionContext {

    CollectedValues values;
    Map<String, Map<String, Object>> results;
    String userId;
    String idempotencyKey;
    int attempt;

    public ActionContext(CollectedValues values, Map<String, Map<String, Object>> results, String userId, String idempotencyKey, int attempt) {
        this.values = values == null ? CollectedValues.empty() : values;
        this.results = Maps.copy(results);
        this.userId = userId;
        this.idempotencyKey = idempotencyKey;
        this.attempt = attempt;
    }
}
