package ru.sbrf.cpri.agent.engine;

import ru.sbrf.cpri.agent.domain.dto.MessageDto;
import ru.sbrf.cpri.agent.kafka.dto.StepCommandEvent;

/** Вход движка: запуск обработки принятого сообщения и выполнение команд шагов, пришедших из Kafka. */
public interface MessageProcessor {

    /** Ставит в очередь первый шаг сообщения — распознавание намерения. */
    void start(MessageDto message);

    /** Выполняет команду шага, пришедшую из Kafka. */
    void onCommand(StepCommandEvent command);
}
