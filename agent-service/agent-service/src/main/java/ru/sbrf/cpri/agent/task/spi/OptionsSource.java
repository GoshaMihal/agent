package ru.sbrf.cpri.agent.task.spi;

import java.util.List;
import ru.sbrf.cpri.agent.domain.model.OptionView;

/**
 * Источник вариантов поля: обычно GET в основной сервис через клиент домена. Получает всё, что собрано к этому моменту, поэтому
 * варианты зависимого поля строятся по значению того, от которого оно зависит (квартиры именно этого дома).
 */
@FunctionalInterface
public interface OptionsSource {

    List<OptionView> options(CollectedValues collected);
}
