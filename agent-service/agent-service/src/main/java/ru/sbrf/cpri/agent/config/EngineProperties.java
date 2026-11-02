package ru.sbrf.cpri.agent.config;

import java.time.Duration;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Настройки движка шагов: повторы, зависшие сообщения. */
@Getter
@Setter
@ConfigurationProperties(prefix = "agent.engine")
public class EngineProperties {

    /** Сколько раз выполняется шаг до статуса FAILED (с первой попытки). */
    private int maxAttempts = 3;
    /** Задержка перед повтором; растёт пропорционально номеру попытки. */
    private Duration retryDelay = Duration.ofSeconds(2);
    /** Сообщение, которое не двигалось дольше этого срока, считается зависшим и получает FAILED. */
    private Duration stuckAfter = Duration.ofMinutes(10);
}
