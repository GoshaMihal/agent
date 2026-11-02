package ru.sbrf.cpri.agent.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import ru.sbrf.cpri.agent.client.dto.GigaChatTokenResponse;

/** OAuth GigaChat: обмен authorization key на токен доступа. */
@FeignClient(name = "gigachat-auth", url = "${gigachat.auth-url}")
public interface GigaChatAuthClient {

    @PostMapping(value = "/api/v2/oauth", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    GigaChatTokenResponse getToken(@RequestHeader("Authorization") String authorizationHeader,
            @RequestHeader("RqUID") String rqUid, @RequestBody String formBody);
}
