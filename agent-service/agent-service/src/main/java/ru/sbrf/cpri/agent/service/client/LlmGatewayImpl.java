package ru.sbrf.cpri.agent.service.client;

import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.sbrf.cpri.agent.client.GigaChatChatClient;
import ru.sbrf.cpri.agent.client.dto.GigaChatCompletionRequest;
import ru.sbrf.cpri.agent.client.dto.GigaChatCompletionResponse;
import ru.sbrf.cpri.agent.client.dto.GigaChatFunctionCall;
import ru.sbrf.cpri.agent.client.dto.GigaChatFunctionDef;
import ru.sbrf.cpri.agent.client.dto.GigaChatMessage;
import ru.sbrf.cpri.agent.config.GigaChatProperties;
import ru.sbrf.cpri.agent.domain.model.LlmCall;
import ru.sbrf.cpri.agent.exceptions.ModelUnavailableException;

/** Принудительный вызов функции GigaChat: temperature 0, до двух попыток, если модель ответила текстом. */
@Slf4j
@Service
@RequiredArgsConstructor
public class LlmGatewayImpl implements LlmGateway {

    private static final int ATTEMPTS = 2;

    private final GigaChatChatClient chatClient;
    private final GigaChatProperties properties;

    @Override
    public Map<String, Object> call(LlmCall call) {
        String model = call.isMatching() ? properties.getMatchingModel() : properties.getModel();
        for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
            GigaChatFunctionCall functionCall = request(model, call);
            if (functionCall != null && functionCall.getArguments() != null) {
                log.info("GigaChat {} [{}]: функция вызвана", call.getFunction().getName(), model);
                // Реплики пользователя могут содержать лишнее, поэтому текст и аргументы — только на уровне DEBUG.
                log.debug("GigaChat {} <- {} -> {}", call.getFunction().getName(), call.getUserText(), functionCall.getArguments());
                return functionCall.getArguments();
            }
            log.info("GigaChat {}: ответ без вызова функции (попытка {})", call.getFunction().getName(), attempt);
        }
        return Map.of();
    }

    private GigaChatFunctionCall request(String model, LlmCall call) {
        GigaChatFunctionDef function = GigaChatFunctionDef.builder().name(call.getFunction().getName())
                .description(call.getFunction().getDescription()).parameters(call.getFunction().getParameters()).build();
        GigaChatCompletionRequest request = GigaChatCompletionRequest.builder().model(model)
                .messages(List.of(GigaChatMessage.system(call.getSystemPrompt()), GigaChatMessage.user(call.getUserText())))
                .functions(List.of(function)).functionCall(Map.of("name", function.getName())).temperature(0.0).build();
        GigaChatCompletionResponse response;
        try {
            response = chatClient.chatCompletions(request);
        } catch (RuntimeException e) {
            log.warn("GigaChat {}: вызов не удался: {}", function.getName(), e.toString());
            throw new ModelUnavailableException("GigaChat " + function.getName() + ": " + e.getMessage(), e);
        }
        if (response == null || response.getChoices() == null || response.getChoices().isEmpty()) {
            return null;
        }
        return response.getChoices().get(0).getMessage().getFunctionCall();
    }
}
