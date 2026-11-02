package ru.sbrf.cpri.agent.config;

import feign.Client;
import java.io.FileInputStream;
import java.io.InputStream;
import java.security.KeyStore;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/** HTTP-клиент Feign с truststore НУЦ Минцифры, если он задан; иначе системный список доверенных сертификатов. */
@Configuration
@RequiredArgsConstructor
public class GigaChatSslConfig {

    private final GigaChatProperties properties;

    @Bean
    @ConditionalOnMissingBean(Client.class)
    public Client feignClient() throws Exception {
        String trustStorePath = properties.getSsl().getTrustStore();
        if (!StringUtils.hasText(trustStorePath)) {
            return new Client.Default(null, null);
        }
        KeyStore trustStore = KeyStore.getInstance("PKCS12");
        try (InputStream in = new FileInputStream(trustStorePath)) {
            trustStore.load(in, properties.getSsl().getTrustStorePassword().toCharArray());
        }
        TrustManagerFactory factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        factory.init(trustStore);
        SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(null, factory.getTrustManagers(), null);
        return new Client.Default(sslContext.getSocketFactory(), HttpsURLConnection.getDefaultHostnameVerifier());
    }
}
