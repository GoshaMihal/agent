package ru.sbrf.cpri.agent.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Часы приложения: «сегодня» для относительных дат пользователя берётся отсюда, чтобы тесты могли его зафиксировать. */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
