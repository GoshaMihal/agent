package ru.sbrf.cpri.agent.engine.impl;

import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.config.EngineProperties;
import ru.sbrf.cpri.agent.engine.RetryPolicy;

/** Повторы шагов: число попыток и задержка, которая растёт с номером попытки. */
@Component
@RequiredArgsConstructor
public class RetryPolicyImpl implements RetryPolicy {

    private final EngineProperties properties;

    @Override
    public boolean canRetry(int attempt) {
        return attempt < properties.getMaxAttempts();
    }

    @Override
    public Duration delay(int attempt) {
        return properties.getRetryDelay().multipliedBy(Math.max(1, attempt));
    }
}
