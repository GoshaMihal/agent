package ru.sbrf.cpri.agent.task.spi;

import java.util.List;
import lombok.Builder;
import lombok.Singular;
import lombok.Value;

/**
 * Описание типового этапа. Когда все обязательные поля заполнены, {@code requiresConfirmation} выбирает между просьбой
 * подтвердить и автозавершением. {@code confirmationTemplate} (необязательный) описывает действие и данные: подстановки —
 * поля этапа; без него текст собирается из списка значений. {@code action} — запросы при завершении и сообщение о результате.
 */
@Value
@Builder
public class StageSpec {

    String id;
    String title;
    String description;
    @Singular
    List<FieldDefinition> fields;
    boolean requiresConfirmation;
    String confirmationTemplate;
    ActionDefinition action;
}
