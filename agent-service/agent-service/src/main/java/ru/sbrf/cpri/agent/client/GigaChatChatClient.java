package ru.sbrf.cpri.agent.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import ru.sbrf.cpri.agent.client.dto.GigaChatCompletionRequest;
import ru.sbrf.cpri.agent.client.dto.GigaChatCompletionResponse;
import ru.sbrf.cpri.agent.client.dto.GigaChatFileResponse;
import ru.sbrf.cpri.agent.config.GigaChatFeignConfig;

/** GigaChat API: загрузка файлов и chat/completions. */
@FeignClient(name = "gigachat-api", url = "${gigachat.api-url}", configuration = GigaChatFeignConfig.class)
public interface GigaChatChatClient {

    @PostMapping(value = "/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    GigaChatFileResponse uploadFile(@RequestPart("file") MultipartFile file, @RequestPart("purpose") String purpose);

    @PostMapping(value = "/chat/completions", consumes = MediaType.APPLICATION_JSON_VALUE)
    GigaChatCompletionResponse chatCompletions(@RequestBody GigaChatCompletionRequest request);
}
