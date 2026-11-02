package ru.sbrf.cpri.agent.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import ru.sbrf.cpri.agent.kafka.dto.StepCommandEvent;

class StepCommandPublisherTest {

    private final StreamBridge bridge = mock(StreamBridge.class);
    @SuppressWarnings("unchecked")
    private final ObjectProvider<StreamBridge> provider = mock(ObjectProvider.class);
    private final ScheduledExecutorService executor = Executors.newScheduledThreadPool(1);
    private final StepCommandPublisher publisher;
    private final StepCommandEvent event = new StepCommandEvent(UUID.randomUUID(), UUID.randomUUID(), 2, -1, "write", 1);

    StepCommandPublisherTest() {
        when(provider.getObject()).thenReturn(bridge);
        publisher = new StepCommandPublisher(provider, executor);
    }

    @AfterEach
    void shutdown() {
        executor.shutdownNow();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void commandGoesToTheStepBindingWithSessionIdAsMessageKey() {
        when(bridge.send(eq(StepCommandPublisher.BINDING), any(Message.class))).thenReturn(true);

        publisher.publish(event);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Message<StepCommandEvent>> captor = ArgumentCaptor.forClass(Message.class);
        verify(bridge, timeout(2000)).send(eq(StepCommandPublisher.BINDING), captor.capture());
        assertThat(captor.getValue().getPayload()).isEqualTo(event);
        assertThat((byte[]) captor.getValue().getHeaders().get(KafkaHeaders.KEY)).isEqualTo(event.getSessionId().toString().getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void insideTransactionCommandIsSentOnlyAfterCommit() {
        when(bridge.send(any(String.class), any(Message.class))).thenReturn(true);
        TransactionSynchronizationManager.initSynchronization();

        publisher.publish(event);

        verify(bridge, never()).send(any(String.class), any(Message.class));
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(bridge, timeout(2000)).send(eq(StepCommandPublisher.BINDING), any(Message.class));
    }

    @Test
    void rolledBackTransactionSendsNothing() throws Exception {
        TransactionSynchronizationManager.initSynchronization();

        publisher.publish(event);
        TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        Thread.sleep(150);
        verify(bridge, never()).send(any(String.class), any(Message.class));
    }

    @Test
    void brokerFailuresAreLoggedNotThrown() {
        when(bridge.send(any(String.class), any(Message.class))).thenReturn(false).thenThrow(new IllegalStateException("брокер недоступен"));

        publisher.publish(event);
        publisher.publish(event);

        verify(bridge, timeout(2000).times(2)).send(any(String.class), any(Message.class));
    }

    @Test
    void delayedCommandIsSentOnlyAfterTheDelay() {
        when(bridge.send(any(String.class), any(Message.class))).thenReturn(true);

        publisher.publishDelayed(event.withAttempt(2), Duration.ofMillis(250));

        verify(bridge, never()).send(any(String.class), any(Message.class));
        await().atMost(Duration.ofSeconds(3)).untilAsserted(() -> verify(bridge).send(eq(StepCommandPublisher.BINDING), any(Message.class)));
    }
}
