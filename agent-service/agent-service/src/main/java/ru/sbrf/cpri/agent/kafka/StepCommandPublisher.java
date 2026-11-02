package ru.sbrf.cpri.agent.kafka;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import ru.sbrf.cpri.agent.kafka.dto.StepCommandEvent;

/**
 * Публикация команд шагов. Внутри транзакции команда уходит только после её фиксации: иначе потребитель может прочитать
 * команду раньше, чем в Postgres появятся данные, на которые она ссылается.
 */
@Slf4j
@Component
public class StepCommandPublisher {

    public static final String BINDING = "stepCommands-out-0";

    private final ObjectProvider<StreamBridge> streamBridge;
    private final ScheduledExecutorService retryScheduler;

    /** Мост берётся при отправке, а не при создании: функциональный потребитель зависит от этого класса, и иначе получился бы цикл. */
    public StepCommandPublisher(ObjectProvider<StreamBridge> streamBridge, ScheduledExecutorService retryScheduler) {
        this.streamBridge = streamBridge;
        this.retryScheduler = retryScheduler;
    }

    /**
     * Отправляет команду после фиксации текущей транзакции (или сразу, если транзакции нет). Отправка идёт в отдельном
     * потоке: запрос пользователя не ждёт брокер, а обработка шага никогда не выполняется внутри чужой транзакции.
     */
    public void publish(StepCommandEvent event) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatch(event);
                }
            });
        } else {
            dispatch(event);
        }
    }

    private void dispatch(StepCommandEvent event) {
        retryScheduler.execute(() -> sendSafely(event));
    }

    /**
     * Повтор с задержкой: Kafka не умеет откладывать доставку, поэтому отправка планируется в этом процессе. Если процесс
     * упадёт до отправки, зависшее сообщение найдёт проверка устаревших сообщений.
     */
    public void publishDelayed(StepCommandEvent event, Duration delay) {
        retryScheduler.schedule(() -> sendSafely(event), delay.toMillis(), TimeUnit.MILLISECONDS);
    }

    private void sendSafely(StepCommandEvent event) {
        try {
            Message<StepCommandEvent> message = MessageBuilder.withPayload(event)
                    .setHeader(KafkaHeaders.KEY, event.getSessionId().toString().getBytes(StandardCharsets.UTF_8)).build();
            if (!streamBridge.getObject().send(BINDING, message)) {
                log.error("Команда шага не отправлена: {}", event);
            }
        } catch (RuntimeException e) {
            log.error("Команда шага не отправлена: {}", event, e);
        }
    }
}
