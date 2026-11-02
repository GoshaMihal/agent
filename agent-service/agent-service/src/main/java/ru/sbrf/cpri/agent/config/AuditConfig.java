package ru.sbrf.cpri.agent.config;

import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import ru.sbrf.cpri.agent.util.CurrentUser;

/** Аудит createdBy / updatedBy: пользователь текущего запроса или шага, иначе сам сервис. */
@Configuration
@EnableJpaAuditing
public class AuditConfig {

    private static final String SYSTEM_USER = "agent-service";

    @Bean
    public AuditorAware<String> auditorAware() {
        return () -> Optional.of(Optional.ofNullable(CurrentUser.get()).orElse(SYSTEM_USER));
    }
}
