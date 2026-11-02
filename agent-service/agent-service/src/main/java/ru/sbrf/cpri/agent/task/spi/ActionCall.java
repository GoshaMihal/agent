package ru.sbrf.cpri.agent.task.spi;

import java.util.Map;

/**
 * Запрос действия этапа в основной сервис (POST, PUT, PATCH, DELETE) через клиент домена. Ответ попадает в шаблон результата
 * и в {@link ActionContext#getResults()} следующих запросов. Технический сбой — исключение: запрос будет повторён. Отказ
 * основного сервиса по бизнес-причине — {@link ru.sbrf.cpri.agent.exceptions.ActionRejectedException}: повтор не поможет.
 */
@FunctionalInterface
public interface ActionCall {

    Map<String, Object> execute(ActionContext ctx);
}
