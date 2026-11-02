package ru.sbrf.cpri.agent.engine;

import java.time.Instant;
import ru.sbrf.cpri.agent.kafka.dto.StepCommandEvent;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/**
 * Решает, что делать после шага, и ставит в очередь ближайший шаг, а не весь план. Сохраняет результат шага и изменение
 * состояния в одной транзакции, поэтому повторная доставка команды ничего не дублирует: по сохранённому результату
 * сообщение просто двигается дальше. Все решения о цикле, уточнении, переходе и завершении принимаются здесь.
 */
public interface StepScheduler {

    /** Фиксирует исход шага и ставит в очередь следующий шаг либо завершает сообщение. */
    void complete(StepCommandEvent cmd, StepOutcome outcome, Instant startedAt);
}
