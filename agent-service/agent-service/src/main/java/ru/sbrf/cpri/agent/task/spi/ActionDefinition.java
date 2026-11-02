package ru.sbrf.cpri.agent.task.spi;

import java.util.Arrays;
import java.util.List;
import lombok.Value;

/**
 * Действие типового этапа: запросы в основной сервис по порядку и шаблон сообщения о результате. В шаблоне {@code {поле}}
 * заменяется текстом значения поля, {@code {запрос.ключ}} — значением из ответа запроса.
 */
@Value
public class ActionDefinition {

    List<ActionRequest> requests;
    String resultTemplate;

    public ActionDefinition(List<ActionRequest> requests, String resultTemplate) {
        this.requests = requests == null ? List.of() : List.copyOf(requests);
        this.resultTemplate = resultTemplate;
    }

    public static ActionDefinition of(String resultTemplate, ActionRequest... requests) {
        return new ActionDefinition(Arrays.asList(requests), resultTemplate);
    }
}
