package ru.sbrf.cpri.agent.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Настройки GigaChat: адреса, ключ, модели и truststore с сертификатом НУЦ Минцифры. */
@Getter
@Setter
@ConfigurationProperties(prefix = "gigachat")
public class GigaChatProperties {

    private String authUrl;
    private String apiUrl;
    private String authorizationKey;
    private String scope;
    /** Модель для разбора реплик и функций. */
    private String model;
    private String audioModel;
    /** Модель для сопоставления названий: на базовой модели в длинных списках пропускаются нужные шаги. */
    private String matchingModel;
    private Ssl ssl = new Ssl();

    @Getter
    @Setter
    public static class Ssl {
        private String trustStore;
        private String trustStorePassword;
    }
}
