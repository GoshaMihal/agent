package ru.sbrf.cpri.agent.service.client;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.sbrf.cpri.agent.client.GigaChatChatClient;
import ru.sbrf.cpri.agent.client.dto.GigaChatCompletionRequest;
import ru.sbrf.cpri.agent.client.dto.GigaChatCompletionResponse;
import ru.sbrf.cpri.agent.client.dto.GigaChatFileResponse;
import ru.sbrf.cpri.agent.client.dto.GigaChatMessage;
import ru.sbrf.cpri.agent.config.GigaChatProperties;
import ru.sbrf.cpri.agent.exceptions.ModelUnavailableException;

@Service
@RequiredArgsConstructor
public class SpeechClientServiceImpl implements SpeechClientService {

    private final GigaChatChatClient chatClient;
    private final GigaChatProperties properties;

    @Override
    public String transcribe(MultipartFile audio) {
        try {
            GigaChatFileResponse uploaded = chatClient.uploadFile(audio, "general");
            GigaChatCompletionRequest request = GigaChatCompletionRequest.builder().model(properties.getAudioModel())
                    .messages(List.of(
                            GigaChatMessage.system("Расшифруй аудио дословно в текст на русском языке. "
                                    + "Ответь только текстом расшифровки, без комментариев."),
                            GigaChatMessage.userWithAttachment("Расшифруй это аудио.", uploaded.getId())))
                    .temperature(0.1).build();
            return content(chatClient.chatCompletions(request));
        } catch (ModelUnavailableException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ModelUnavailableException("Транскрибация не удалась: " + e.getMessage(), e);
        }
    }

    static String content(GigaChatCompletionResponse response) {
        if (response == null || response.getChoices() == null || response.getChoices().isEmpty()) {
            return "";
        }
        String content = response.getChoices().get(0).getMessage().getContent();
        return content == null ? "" : content;
    }
}
