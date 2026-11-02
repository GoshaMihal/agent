package ru.sbrf.cpri.agent.config;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Планировщик отложенных повторов команд шагов и проверки зависших сообщений. */
@Configuration
@EnableScheduling
public class SchedulingConfig {

    @Bean(destroyMethod = "shutdownNow")
    public ScheduledExecutorService retryScheduler() {
        return Executors.newScheduledThreadPool(2, r -> {
            Thread thread = new Thread(r, "step-retry");
            thread.setDaemon(true);
            return thread;
        });
    }
}
