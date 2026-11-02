package ru.sbrf.cpri.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import ru.sbrf.cpri.agent.api.controller.AuthHeaders;
import ru.sbrf.cpri.agent.exceptions.ModelUnavailableException;
import ru.sbrf.cpri.agent.service.dao.SessionDaoService;
import ru.sbrf.cpri.agent.support.AbstractAgentTest;

/** Контракт API: создание сессии, коды ответов, изоляция пользователей, история, аудио и файлы. */
class SessionApiTest extends AbstractAgentTest {

    @Autowired
    SessionDaoService sessions;

    @Test
    void unclearTaskReturnsQuestionWithTaskListAndCreatesNoSession() throws Exception {
        llm.on("select_task", Map.of("task", "unclear"));

        MvcResult result = postSession(USER, "что-то непонятное");

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        JsonNode body = json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(body.get("reply").asText()).contains("Заполнение обследования");
        assertThat(body.at("/tasks/0/id").asText()).isEqualTo("FILL_INSPECTION");
        assertThat(jdbc.queryForObject("select count(*) from agent.sessions", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from agent.messages", Integer.class)).isZero();
    }

    @Test
    void createdSessionReturnsTaskAndFirstMessageId() throws Exception {
        MvcResult result = postSession(USER, "Начинаю обследование Крыльцо");

        assertThat(result.getResponse().getStatus()).isEqualTo(201);
        JsonNode body = json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(body.at("/task/id").asText()).isEqualTo("FILL_INSPECTION");
        assertThat(body.at("/task/title").asText()).isEqualTo("Заполнение обследования");
        assertThat(UUID.fromString(body.get("sessionId").asText())).isNotNull();
        assertThat(UUID.fromString(body.get("messageId").asText())).isNotNull();
    }

    @Test
    void blankTextAndMissingUserHeaderAreRejected() throws Exception {
        assertThat(postSession(USER, "  ").getResponse().getStatus()).isEqualTo(400);
        MvcResult noHeader = mvc.perform(post("/api/v2/sessions").contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"x\"}")).andReturn();
        assertThat(noHeader.getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void modelOutageDuringSessionCreationAnswers503AndStoresNothing() throws Exception {
        llm.failWith(new ModelUnavailableException("модель недоступна"));

        assertThat(postSession(USER, "Начинаю обследование Крыльцо").getResponse().getStatus()).isEqualTo(503);
        assertThat(jdbc.queryForObject("select count(*) from agent.sessions", Integer.class)).isZero();
    }

    @Test
    void sessionsAreVisibleOnlyToTheirOwner() throws Exception {
        Chat chat = startFilling();

        MvcResult foreignStatus = mvc.perform(get("/api/v2/sessions/" + chat.sessionId + "/messages/" + chat.last.get("messageId").asText())
                .header(AuthHeaders.EMPLOYEE_NUMBER, "somebody-else")).andReturn();
        MvcResult foreignSend = mvc.perform(post("/api/v2/sessions/" + chat.sessionId + "/messages").header(AuthHeaders.EMPLOYEE_NUMBER, "somebody-else")
                .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"привет\"}")).andReturn();
        MvcResult foreignList = mvc.perform(get("/api/v2/sessions").header(AuthHeaders.EMPLOYEE_NUMBER, "somebody-else")).andReturn();

        assertThat(foreignStatus.getResponse().getStatus()).isEqualTo(404);
        assertThat(foreignSend.getResponse().getStatus()).isEqualTo(404);
        assertThat(foreignList.getResponse().getContentAsString()).isEqualTo("[]");
    }

    @Test
    void busySessionRejectsMessagesAndDeletionWith409() throws Exception {
        Chat chat = startFilling();
        assertThat(sessions.tryAcquireLock(chat.sessionId, UUID.randomUUID())).isTrue();

        assertThat(chat.sendStatus("толщина 40")).isEqualTo(409);
        assertThat(chat.deleteSession()).isEqualTo(409);
        assertThat(chat.sessionRow().get("busy").asBoolean()).isTrue();
        assertThat(sessions.tryAcquireLock(chat.sessionId, UUID.randomUUID())).as("замок атомарен").isFalse();
    }

    @Test
    void deletedSessionDisappearsFromListAndStopsAcceptingMessages() throws Exception {
        Chat chat = startFilling();

        assertThat(chat.deleteSession()).isEqualTo(204);

        assertThat(chat.sessionRow()).isNull();
        assertThat(chat.sendStatus("привет")).isEqualTo(404);
        assertThat(chat.deleteSession()).isEqualTo(404);
    }

    @Test
    void historyHasUserAndAgentRepliesInOrder() throws Exception {
        Chat chat = startFilling();
        modelStructures();
        llm.on("structure_message", Map.of("items", java.util.List.of()));
        chat.say("привет");

        MvcResult result = mvc.perform(get("/api/v2/sessions/" + chat.sessionId + "/messages").header(AuthHeaders.EMPLOYEE_NUMBER, USER)).andReturn();
        JsonNode history = json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));

        assertThat(history).hasSize(4);
        assertThat(history.get(0).get("role").asText()).isEqualTo("USER");
        assertThat(history.get(0).get("text").asText()).isEqualTo("Начинаю обследование Крыльцо");
        assertThat(history.get(1).get("role").asText()).isEqualTo("AGENT");
        assertThat(history.get(1).get("text").asText()).startsWith("Начинаем обследование");
        assertThat(history.get(2).get("text").asText()).isEqualTo("привет");
        assertThat(history.get(3).get("text").asText()).startsWith("Не нашёл в сообщении шагов");
    }

    @Test
    void audioIsTranscribedAndFilesAreAnalyzedWithoutSession() throws Exception {
        MockMultipartFile audio = new MockMultipartFile("file", "voice.wav", "audio/wav", new byte[] {1, 2, 3});
        MvcResult transcribed = mvc.perform(multipart("/api/v2/audio/transcribe").file(audio)).andReturn();
        assertThat(transcribed.getResponse().getStatus()).isEqualTo(200);
        assertThat(json.readTree(transcribed.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("text").asText()).isEqualTo("расшифровка voice.wav");

        MockMultipartFile file = new MockMultipartFile("file", "plan.pdf", "application/pdf", new byte[] {1});
        MockMultipartFile prompt = new MockMultipartFile("prompt", "", "text/plain", "кратко".getBytes(StandardCharsets.UTF_8));
        MvcResult analyzed = mvc.perform(multipart("/api/v2/files/analyze").file(file).file(prompt)).andReturn();
        assertThat(analyzed.getResponse().getStatus()).isEqualTo(200);
        assertThat(json.readTree(analyzed.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("text").asText()).isEqualTo("анализ plan.pdf: кратко");
    }

    @Test
    void emptyAudioAndEmptyFileAreRejected() throws Exception {
        MockMultipartFile empty = new MockMultipartFile("file", "voice.wav", "audio/wav", new byte[0]);
        assertThat(mvc.perform(multipart("/api/v2/audio/transcribe").file(empty)).andReturn().getResponse().getStatus()).isEqualTo(400);

        MockMultipartFile file = new MockMultipartFile("file", "plan.pdf", "application/pdf", new byte[] {1});
        MockMultipartFile blankPrompt = new MockMultipartFile("prompt", "", "text/plain", " ".getBytes(StandardCharsets.UTF_8));
        assertThat(mvc.perform(multipart("/api/v2/files/analyze").file(file).file(blankPrompt)).andReturn().getResponse().getStatus()).isEqualTo(400);
    }
}
