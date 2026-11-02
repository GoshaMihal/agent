package ru.sbrf.cpri.agent.engine;

import java.time.Duration;

/** Повторы шагов: число попыток и задержка, которая растёт с номером попытки. */
public interface RetryPolicy {

    /** Можно ли повторить шаг после попытки с номером {@code attempt}. */
    boolean canRetry(int attempt);

    /** Задержка перед повтором: растёт с номером попытки. */
    Duration delay(int attempt);
}
