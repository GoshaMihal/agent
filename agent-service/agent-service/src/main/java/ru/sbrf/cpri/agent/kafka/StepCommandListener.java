package ru.sbrf.cpri.agent.kafka;

import java.util.function.Consumer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.sbrf.cpri.agent.engine.MessageProcessor;
import ru.sbrf.cpri.agent.kafka.dto.StepCommandEvent;

/** Потребитель топика команд шагов: функциональный бин Spring Cloud Stream, привязка stepCommandConsumer-in-0. */
@Configuration
public class StepCommandListener {

    @Bean
    public Consumer<StepCommandEvent> stepCommandConsumer(MessageProcessor processor) {
        return processor::onCommand;
    }
}
