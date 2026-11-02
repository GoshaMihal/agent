package ru.sbrf.cpri.agent.service.client;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.sbrf.cpri.agent.client.GigaChatChatClient;
import ru.sbrf.cpri.agent.client.dto.GigaChatCompletionRequest;
import ru.sbrf.cpri.agent.client.dto.GigaChatFileResponse;
import ru.sbrf.cpri.agent.client.dto.GigaChatMessage;
import ru.sbrf.cpri.agent.config.GigaChatProperties;
import ru.sbrf.cpri.agent.exceptions.ModelUnavailableException;

@Service
@RequiredArgsConstructor
public class FileAnalysisClientServiceImpl implements FileAnalysisClientService {

    private final GigaChatChatClient chatClient;
    private final GigaChatProperties properties;

    @Override
    public String analyze(MultipartFile file, String prompt) {
        try {
            GigaChatFileResponse uploaded = chatClient.uploadFile(file, "general");
            GigaChatCompletionRequest request = GigaChatCompletionRequest.builder().model(properties.getModel())
                    .messages(List.of(GigaChatMessage.userWithAttachment(prompt, uploaded.getId()))).temperature(0.1).build();
            return SpeechClientServiceImpl.content(chatClient.chatCompletions(request));
        } catch (RuntimeException e) {
            throw new ModelUnavailableException("Анализ файла не удался: " + e.getMessage(), e);
        }
    }
}
