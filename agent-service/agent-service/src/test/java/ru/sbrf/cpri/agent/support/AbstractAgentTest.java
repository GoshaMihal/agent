package ru.sbrf.cpri.agent.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.stream.binder.test.TestChannelBinderConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import ru.sbrf.cpri.agent.api.controller.AuthHeaders;

/**
 * Сквозная база: настоящий контекст (Postgres заменён H2 в режиме PostgreSQL, Kafka — тестовым биндером Spring Cloud Stream,
 * который доставляет команду шага потребителю сразу), модель и inspections-service подменены.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestChannelBinderConfiguration.class, TestAgentConfig.class})
public abstract class AbstractAgentTest {

    protected static final String USER = "user-1";

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected ObjectMapper json;
    @Autowired
    protected FakeLlm llm;
    @Autowired
    protected FakeInspections inspections;
    @Autowired
    protected FakeProjects projects;
    @Autowired
    protected JdbcTemplate jdbc;

    @BeforeEach
    void resetWorld() {
        settle();
        for (String table : List.of("step_results", "message_items", "session_state", "messages", "sessions")) {
            jdbc.update("delete from agent." + table);
        }
        llm.reset();
        inspections.reset();
        projects.reset();
        llm.on("select_task", Map.of("task", "FILL_INSPECTION"));
        llm.on("detect_intent", Map.of("intent", "dialog"));
        llm.on("select_inspection", Map.of("inspection", "I1"));
    }

    /** Предыдущий тест мог оставить цепочку шагов в работе: ждём её конца, чтобы очистка таблиц ей не мешала. */
    private void settle() {
        try {
            await().atMost(Duration.ofSeconds(5)).pollInterval(Duration.ofMillis(20)).until(() -> jdbc.queryForObject(
                    "select count(*) from agent.messages where status in ('QUEUED','RUNNING')", Integer.class) == 0);
        } catch (org.awaitility.core.ConditionTimeoutException ignored) {
            // сообщение, которое тест оставил зависшим намеренно
        }
    }

    // ---------------------------------------------------------------- вызовы API

    protected MvcResult postSession(String user, String text) throws Exception {
        return mvc.perform(post("/api/v2/sessions").header(AuthHeaders.EMPLOYEE_NUMBER, user).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("text", text)))).andReturn();
    }

    /** Создаёт сессию и ждёт обработки первого сообщения. */
    protected Chat startChat(String text) throws Exception {
        MvcResult result = postSession(USER, text);
        assertThat(result.getResponse().getStatus()).isEqualTo(201);
        JsonNode body = json.readTree(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
        Chat chat = new Chat(UUID.fromString(body.get("sessionId").asText()));
        chat.last = chat.waitDone(UUID.fromString(body.get("messageId").asText()));
        return chat;
    }

    /** Сессия в этапе заполнения: обследование «Крыльцо» уже выбрано. */
    protected Chat startFilling() throws Exception {
        Chat chat = startChat("Начинаю обследование Крыльцо");
        assertThat(chat.last.at("/result/reply").asText()).startsWith("Начинаем обследование «Крыльцо»");
        return chat;
    }

    /** Реплика пользователя в одной сессии. */
    public class Chat {
        public final UUID sessionId;
        public JsonNode last;

        public Chat(UUID sessionId) {
            this.sessionId = sessionId;
        }

        /** Отправляет сообщение, ждёт обработки и возвращает статус сообщения. */
        public JsonNode say(String text) throws Exception {
            last = waitDone(accept(text));
            return last;
        }

        public UUID accept(String text) throws Exception {
            MvcResult result = mvc.perform(post("/api/v2/sessions/" + sessionId + "/messages").header(AuthHeaders.EMPLOYEE_NUMBER, USER)
                    .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("text", text)))).andReturn();
            assertThat(result.getResponse().getStatus()).as(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).isEqualTo(202);
            return UUID.fromString(json.readTree(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).get("messageId").asText());
        }

        public int sendStatus(String text) throws Exception {
            return mvc.perform(post("/api/v2/sessions/" + sessionId + "/messages").header(AuthHeaders.EMPLOYEE_NUMBER, USER)
                    .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("text", text)))).andReturn()
                    .getResponse().getStatus();
        }

        public JsonNode status(UUID messageId) throws Exception {
            MvcResult result = mvc.perform(get("/api/v2/sessions/" + sessionId + "/messages/" + messageId)
                    .header(AuthHeaders.EMPLOYEE_NUMBER, USER)).andReturn();
            assertThat(result.getResponse().getStatus()).isEqualTo(200);
            return json.readTree(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
        }

        /** Ждёт DONE или FAILED (polling, как делает фронт). */
        public JsonNode waitDone(UUID messageId) {
            JsonNode[] holder = new JsonNode[1];
            await().atMost(Duration.ofSeconds(15)).pollInterval(Duration.ofMillis(25)).until(() -> {
                holder[0] = status(messageId);
                String status = holder[0].get("status").asText();
                return status.equals("DONE") || status.equals("FAILED");
            });
            return holder[0];
        }

        public String reply() {
            return last.at("/result/reply").asText();
        }

        public String stage() {
            return last.at("/result/stage").asText();
        }

        public List<String> stepNames() {
            return last.get("steps").findValuesAsText("name");
        }

        public JsonNode sessionRow() throws Exception {
            MvcResult result = mvc.perform(get("/api/v2/sessions").header(AuthHeaders.EMPLOYEE_NUMBER, USER)).andReturn();
            for (JsonNode node : json.readTree(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8))) {
                if (node.get("id").asText().equals(sessionId.toString())) {
                    return node;
                }
            }
            return null;
        }

        public int deleteSession() throws Exception {
            return mvc.perform(MockMvcRequestBuilders.delete("/api/v2/sessions/" + sessionId).header(AuthHeaders.EMPLOYEE_NUMBER, USER)).andReturn().getResponse().getStatus();
        }
    }

    // ---------------------------------------------------------------- сценарии модели

    /** structure_message вернёт эти части: каждая — {fragment, step, value}. */
    protected void modelStructures(Map<String, Object>... parts) {
        llm.on("structure_message", Map.of("items", List.of(parts)));
        llm.on("find_missed", Map.of("missed", List.of()));
    }

    protected static Map<String, Object> part(String fragment, String step, String value) {
        return Map.of("fragment", fragment, "step", step, "value", value, "change_existing", false);
    }

    /** match_steps вернёт эти шаги каталога по порядковым номерам (S1 — первый шаг первой группы). */
    protected void modelMatchesSteps(String... aliases) {
        llm.on("match_steps", Map.of("step_ids", List.of(aliases)));
    }
}
