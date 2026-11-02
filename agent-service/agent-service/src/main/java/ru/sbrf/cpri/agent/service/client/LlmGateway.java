package ru.sbrf.cpri.agent.service.client;

import java.util.Map;
import ru.sbrf.cpri.agent.domain.model.LlmCall;

/** Доступ к модели: принудительный вызов функции с аргументами в виде карты. Реализация скрывает конкретный клиент. */
public interface LlmGateway {

    /** Аргументы функции, которые вернула модель; пустая карта, если модель не вызвала функцию. */
    Map<String, Object> call(LlmCall call);
}
