package ru.sbrf.cpri.agent.config;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import ru.sbrf.cpri.agent.api.controller.AuthHeaders;
import ru.sbrf.cpri.agent.util.CurrentUser;

/**
 * Настройки Feign-клиентов основных сервисов: пользователь шага передаётся заголовком. Класс без {@code @Configuration},
 * чтобы он применялся только к клиентам, которые на него ссылаются.
 */
public class MainServiceFeignConfig {

    @Bean
    public RequestInterceptor employeeNumberInterceptor() {
        return template -> {
            String employee = CurrentUser.get();
            if (employee != null) {
                template.header(AuthHeaders.EMPLOYEE_NUMBER, employee);
            }
        };
    }
}
