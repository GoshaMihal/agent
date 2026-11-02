package ru.sbrf.cpri.agent.engine.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.domain.dto.MessageDto;
import ru.sbrf.cpri.agent.engine.MessageProcessor;
import ru.sbrf.cpri.agent.engine.PlatformStep;
import ru.sbrf.cpri.agent.engine.StepRunner;
import ru.sbrf.cpri.agent.kafka.StepCommandPublisher;
import ru.sbrf.cpri.agent.kafka.dto.StepCommandEvent;

/** Вход движка: запуск обработки принятого сообщения и выполнение команд шагов, пришедших из Kafka. */
@Component
@RequiredArgsConstructor
public class MessageProcessorImpl implements MessageProcessor {

    private final StepCommandPublisher publisher;
    private final StepRunner runner;

    @Override
    public void start(MessageDto message) {
        publisher.publish(new StepCommandEvent(message.getId(), message.getSessionId(), 0, -1, PlatformStep.DETECT_INTENT, 1));
    }

    @Override
    public void onCommand(StepCommandEvent command) {
        runner.run(command);
    }
}
