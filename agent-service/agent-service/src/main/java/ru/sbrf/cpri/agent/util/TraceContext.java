package ru.sbrf.cpri.agent.util;

import java.util.UUID;
import org.slf4j.MDC;

/** Контекст логов: по sessionId и messageId видно все шаги одного сообщения. */
public final class TraceContext {

    private TraceContext() {
    }

    public static AutoCloseable with(UUID sessionId, UUID messageId, int stepIndex) {
        MDC.put("sessionId", String.valueOf(sessionId));
        MDC.put("messageId", String.valueOf(messageId));
        MDC.put("stepIndex", String.valueOf(stepIndex));
        return () -> {
            MDC.remove("sessionId");
            MDC.remove("messageId");
            MDC.remove("stepIndex");
        };
    }
}
