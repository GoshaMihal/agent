package ru.sbrf.cpri.agent.service.client;

import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.sbrf.cpri.agent.client.GigaChatAuthClient;
import ru.sbrf.cpri.agent.client.dto.GigaChatTokenResponse;
import ru.sbrf.cpri.agent.config.GigaChatProperties;

@Service
@RequiredArgsConstructor
public class GigaChatTokenServiceImpl implements GigaChatTokenService {

    private static final long REFRESH_BEFORE_EXPIRY_SECONDS = 30;

    private final GigaChatAuthClient authClient;
    private final GigaChatProperties properties;

    private String cachedToken;
    private Instant expiresAt = Instant.EPOCH;

    @Override
    public synchronized String getValidToken() {
        if (cachedToken == null || Instant.now().isAfter(expiresAt.minusSeconds(REFRESH_BEFORE_EXPIRY_SECONDS))) {
            GigaChatTokenResponse response = authClient.getToken("Basic " + properties.getAuthorizationKey(),
                    UUID.randomUUID().toString(), "scope=" + properties.getScope());
            cachedToken = response.getAccessToken();
            expiresAt = Instant.ofEpochMilli(response.getExpiresAt());
        }
        return cachedToken;
    }
}
