package ru.sbrf.cpri.agent.config;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import ru.sbrf.cpri.agent.service.client.GigaChatTokenService;

/** Настройки Feign-клиента GigaChat API: токен доступа в каждом запросе. Класс без {@code @Configuration}. */
public class GigaChatFeignConfig {

    @Bean
    public RequestInterceptor bearerTokenInterceptor(GigaChatTokenService tokenService) {
        return template -> template.header("Authorization", "Bearer " + tokenService.getValidToken());
    }
}
