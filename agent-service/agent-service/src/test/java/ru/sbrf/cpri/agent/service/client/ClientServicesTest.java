package ru.sbrf.cpri.agent.service.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import ru.sbrf.cpri.agent.client.GigaChatAuthClient;
import ru.sbrf.cpri.agent.client.GigaChatChatClient;
import ru.sbrf.cpri.agent.client.InspectionsClient;
import ru.sbrf.cpri.agent.client.dto.GigaChatChoice;
import ru.sbrf.cpri.agent.client.dto.GigaChatCompletionRequest;
import ru.sbrf.cpri.agent.client.dto.GigaChatCompletionResponse;
import ru.sbrf.cpri.agent.client.dto.GigaChatFileResponse;
import ru.sbrf.cpri.agent.client.dto.GigaChatFunctionCall;
import ru.sbrf.cpri.agent.client.dto.GigaChatMessage;
import ru.sbrf.cpri.agent.client.dto.GigaChatTokenResponse;
import ru.sbrf.cpri.agent.client.dto.InspectionAnswerDto;
import ru.sbrf.cpri.agent.client.dto.InspectionAnswerUpdateRequestDto;
import ru.sbrf.cpri.agent.config.GigaChatProperties;
import ru.sbrf.cpri.agent.domain.model.LlmCall;
import ru.sbrf.cpri.agent.exceptions.ModelUnavailableException;
import ru.sbrf.cpri.agent.exceptions.StepFailedException;
import ru.sbrf.cpri.agent.util.Schemas;

class ClientServicesTest {

    private final GigaChatChatClient chat = mock(GigaChatChatClient.class);
    private final GigaChatProperties properties = properties();

    private static GigaChatProperties properties() {
        GigaChatProperties p = new GigaChatProperties();
        p.setModel("model-main");
        p.setMatchingModel("model-matching");
        p.setAudioModel("model-audio");
        p.setAuthorizationKey("key");
        p.setScope("SCOPE");
        return p;
    }

    private static GigaChatCompletionResponse functionCall(Map<String, Object> args) {
        GigaChatMessage message = GigaChatMessage.builder().role("assistant").functionCall(new GigaChatFunctionCall("f", args)).build();
        return new GigaChatCompletionResponse(List.of(new GigaChatChoice(message, "function_call")));
    }

    private static GigaChatCompletionResponse text(String content) {
        return new GigaChatCompletionResponse(List.of(new GigaChatChoice(GigaChatMessage.builder().role("assistant").content(content).build(), "stop")));
    }

    private static LlmCall call(boolean matching) {
        var function = Schemas.function("pick", "выбор", Map.of("x", Schemas.string("значение")), "x");
        return matching ? LlmCall.matching("система", "пользователь", function) : LlmCall.of("система", "пользователь", function);
    }

    // ------------------------------------------------------------------ LlmGateway

    @Test
    void gatewayForcesTheFunctionWithZeroTemperatureAndPicksModelByKind() {
        when(chat.chatCompletions(any())).thenReturn(functionCall(Map.of("x", "значение")));
        LlmGatewayImpl gateway = new LlmGatewayImpl(chat, properties);

        assertThat(gateway.call(call(false))).containsEntry("x", "значение");
        gateway.call(call(true));

        ArgumentCaptor<GigaChatCompletionRequest> captor = ArgumentCaptor.forClass(GigaChatCompletionRequest.class);
        verify(chat, times(2)).chatCompletions(captor.capture());
        GigaChatCompletionRequest first = captor.getAllValues().get(0);
        assertThat(first.getModel()).isEqualTo("model-main");
        assertThat(captor.getAllValues().get(1).getModel()).isEqualTo("model-matching");
        assertThat(first.getTemperature()).isZero();
        assertThat(first.getFunctionCall()).isEqualTo(Map.of("name", "pick"));
        assertThat(first.getFunctions()).singleElement().extracting("name").isEqualTo("pick");
        assertThat(first.getMessages()).extracting(GigaChatMessage::getRole).containsExactly("system", "user");
    }

    @Test
    void gatewayAsksOnceMoreWhenModelAnswersWithTextAndGivesUpAfterTwoAttempts() {
        when(chat.chatCompletions(any())).thenReturn(text("просто текст"), functionCall(Map.of("x", "со второй попытки")));
        assertThat(new LlmGatewayImpl(chat, properties).call(call(false))).containsEntry("x", "со второй попытки");

        GigaChatChatClient silent = mock(GigaChatChatClient.class);
        when(silent.chatCompletions(any())).thenReturn(text("текст"), new GigaChatCompletionResponse(List.of()));
        assertThat(new LlmGatewayImpl(silent, properties).call(call(false))).isEmpty();
        verify(silent, times(2)).chatCompletions(any());
    }

    @Test
    void gatewayWrapsTransportErrorsIntoModelUnavailable() {
        when(chat.chatCompletions(any())).thenThrow(new RuntimeException("503"));

        assertThatThrownBy(() -> new LlmGatewayImpl(chat, properties).call(call(false))).isInstanceOf(ModelUnavailableException.class)
                .hasMessageContaining("pick").hasMessageContaining("503");
    }

    // ------------------------------------------------------------------ токен

    @Test
    void tokenIsCachedUntilItExpiresAndRefreshedAfterwards() {
        GigaChatAuthClient auth = mock(GigaChatAuthClient.class);
        when(auth.getToken(anyString(), anyString(), anyString()))
                .thenReturn(new GigaChatTokenResponse("first", Instant.now().plusSeconds(3600).toEpochMilli()))
                .thenReturn(new GigaChatTokenResponse("second", Instant.now().plusSeconds(3600).toEpochMilli()));
        GigaChatTokenServiceImpl tokens = new GigaChatTokenServiceImpl(auth, properties);

        assertThat(tokens.getValidToken()).isEqualTo("first");
        assertThat(tokens.getValidToken()).isEqualTo("first");
        verify(auth, times(1)).getToken(eq("Basic key"), anyString(), eq("scope=SCOPE"));

        GigaChatAuthClient expiring = mock(GigaChatAuthClient.class);
        when(expiring.getToken(anyString(), anyString(), anyString())).thenReturn(new GigaChatTokenResponse("old", Instant.now().plusSeconds(5).toEpochMilli()),
                new GigaChatTokenResponse("new", Instant.now().plusSeconds(3600).toEpochMilli()));
        GigaChatTokenServiceImpl shortLived = new GigaChatTokenServiceImpl(expiring, properties);
        assertThat(shortLived.getValidToken()).isEqualTo("old");
        assertThat(shortLived.getValidToken()).as("до конца срока меньше 30 секунд — обновляем").isEqualTo("new");
    }

    // ------------------------------------------------------------------ аудио и файлы

    @Test
    void speechUploadsAudioAndReturnsModelTranscript() {
        when(chat.uploadFile(any(), eq("general"))).thenReturn(new GigaChatFileResponse("file-1", "a.wav", 3, "general"));
        when(chat.chatCompletions(any())).thenReturn(text("расшифровка"));

        String result = new SpeechClientServiceImpl(chat, properties).transcribe(new MockMultipartFile("file", "a.wav", "audio/wav", new byte[] {1}));

        assertThat(result).isEqualTo("расшифровка");
        ArgumentCaptor<GigaChatCompletionRequest> captor = ArgumentCaptor.forClass(GigaChatCompletionRequest.class);
        verify(chat).chatCompletions(captor.capture());
        assertThat(captor.getValue().getModel()).isEqualTo("model-audio");
        assertThat(captor.getValue().getMessages().get(1).getAttachments()).containsExactly("file-1");
    }

    @Test
    void speechAndFileAnalysisTurnFailuresIntoModelUnavailableAndTolerateEmptyAnswers() {
        MockMultipartFile file = new MockMultipartFile("file", "a.wav", "audio/wav", new byte[] {1});
        when(chat.uploadFile(any(), anyString())).thenThrow(new RuntimeException("нет связи"));

        assertThatThrownBy(() -> new SpeechClientServiceImpl(chat, properties).transcribe(file)).isInstanceOf(ModelUnavailableException.class);
        assertThatThrownBy(() -> new FileAnalysisClientServiceImpl(chat, properties).analyze(file, "что внутри")).isInstanceOf(ModelUnavailableException.class);

        GigaChatChatClient empty = mock(GigaChatChatClient.class);
        when(empty.uploadFile(any(), anyString())).thenReturn(new GigaChatFileResponse("f", "a", 1, "general"));
        when(empty.chatCompletions(any())).thenReturn(new GigaChatCompletionResponse(List.of()));
        assertThat(new FileAnalysisClientServiceImpl(empty, properties).analyze(file, "что внутри")).isEmpty();
    }

    @Test
    void fileAnalysisSendsThePromptWithTheAttachment() {
        when(chat.uploadFile(any(), eq("general"))).thenReturn(new GigaChatFileResponse("file-9", "plan.pdf", 1, "general"));
        when(chat.chatCompletions(any())).thenReturn(text("краткое содержание"));

        String result = new FileAnalysisClientServiceImpl(chat, properties).analyze(new MockMultipartFile("file", "plan.pdf", "application/pdf", new byte[] {1}), "кратко");

        assertThat(result).isEqualTo("краткое содержание");
        ArgumentCaptor<GigaChatCompletionRequest> captor = ArgumentCaptor.forClass(GigaChatCompletionRequest.class);
        verify(chat).chatCompletions(captor.capture());
        assertThat(captor.getValue().getMessages()).singleElement().satisfies(m -> {
            assertThat(m.getContent()).isEqualTo("кратко");
            assertThat(m.getAttachments()).containsExactly("file-9");
        });
    }

    // ------------------------------------------------------------------ inspections-service

    @Test
    void inspectionsWrapperPassesIdempotencyKeyAndBodyAndWrapsFailures() {
        InspectionsClient feign = mock(InspectionsClient.class);
        when(feign.putStepAnswer(eq("i1"), eq("s1"), eq("key-1"), any())).thenReturn(new InspectionAnswerDto("a", "t", "40", "q", "s1"));
        InspectionsClientServiceImpl service = new InspectionsClientServiceImpl(feign);

        assertThat(service.putAnswer("i1", "s1", "40", "key-1").getAnswer()).isEqualTo("40");
        ArgumentCaptor<InspectionAnswerUpdateRequestDto> body = ArgumentCaptor.forClass(InspectionAnswerUpdateRequestDto.class);
        verify(feign).putStepAnswer(eq("i1"), eq("s1"), eq("key-1"), body.capture());
        assertThat(body.getValue().getAnswer()).isEqualTo("40");

        when(feign.getInspections()).thenThrow(new RuntimeException("500"));
        when(feign.getGroups("sc")).thenReturn(List.of());
        when(feign.getSteps("sc", "g")).thenReturn(List.of());
        when(feign.getAnswers("i1")).thenReturn(List.of());
        assertThat(service.groups("sc")).isEmpty();
        assertThat(service.steps("sc", "g")).isEmpty();
        assertThat(service.answers("i1")).isEmpty();
        assertThatThrownBy(service::inspections).isInstanceOf(StepFailedException.class).hasMessageContaining("список обследований");
        verify(feign, never()).getGroups("other");
    }
}
