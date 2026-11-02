package ru.sbrf.cpri.agent.client.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
/** Токен доступа GigaChat. */
@Data
@NoArgsConstructor
@AllArgsConstructor

public class GigaChatTokenResponse {
    @JsonProperty("access_token")
    private String accessToken;

    @JsonProperty("expires_at")
    private long expiresAt;
}
