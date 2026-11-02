package ru.sbrf.cpri.agent.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.domain.model.MessageResult;
import ru.sbrf.cpri.agent.domain.model.OptionView;
import ru.sbrf.cpri.agent.domain.model.PendingQuestion;
import ru.sbrf.cpri.agent.domain.model.SuspendedLoop;
import ru.sbrf.cpri.agent.kafka.dto.StepCommandEvent;
import ru.sbrf.cpri.agent.task.inspection.model.AnswerType;
import ru.sbrf.cpri.agent.task.inspection.model.Catalog;
import ru.sbrf.cpri.agent.task.inspection.model.Group;
import ru.sbrf.cpri.agent.task.inspection.model.Part;
import ru.sbrf.cpri.agent.task.inspection.model.Step;
import ru.sbrf.cpri.agent.task.spi.BranchResult;
import ru.sbrf.cpri.agent.task.spi.ClarificationResult;
import ru.sbrf.cpri.agent.task.spi.ExitDecision;
import ru.sbrf.cpri.agent.task.spi.LoopItem;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;
import ru.sbrf.cpri.agent.task.spi.Transition;
import ru.sbrf.cpri.agent.enums.Scope;
import ru.sbrf.cpri.agent.util.JsonUtils;

/**
 * Значения движка и задач неизменяемы, равны по содержимому и сохраняются в json (базе и Kafka) теми же полями, что и раньше.
 * Тест не вызывает методы чтения полей: он проверяет поведение, а не вид класса.
 */
class ValueObjectsTest {

    private static final ObjectMapper READER = new ObjectMapper();

    private static JsonNode tree(Object value) throws Exception {
        return READER.readTree(JsonUtils.toJson(value));
    }

    private static List<String> fieldNames(JsonNode node) {
        List<String> names = new ArrayList<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }

    // ------------------------------------------------------------------ json: то, что лежит в базе и в Kafka

    @Test
    void messageResultKeepsItsJsonFieldsAndSurvivesRoundTrip() throws Exception {
        MessageResult result = new MessageResult("Готово", List.of(new OptionView("a", "Вариант А")), true, "FINISHED", "Подтвердите?", Map.of());

        assertThat(fieldNames(tree(result))).containsExactlyInAnyOrder("reply", "options", "finished", "stage", "pendingQuestion", "payload");
        assertThat(tree(result).get("finished").asBoolean()).isTrue();
        assertThat(tree(result).at("/options/0/label").asText()).isEqualTo("Вариант А");
        assertThat(JsonUtils.fromJson(JsonUtils.toJson(result), MessageResult.class)).isEqualTo(result);
    }

    @Test
    void messageResultKeepsItsPayloadThroughJsonRoundTrip() throws Exception {
        MessageResult result = new MessageResult("Отчёт", List.of(), true, "FINISHED", null, Map.of("projectIds", List.of("p1", "p2")));

        assertThat(tree(result).at("/payload/projectIds/1").asText()).isEqualTo("p2");
        assertThat(JsonUtils.fromJson(JsonUtils.toJson(result), MessageResult.class)).isEqualTo(result);
    }

    @Test
    void messageResultStoredBeforePayloadExistedReadsWithAnEmptyPayload() {
        MessageResult old = JsonUtils.fromJson("{\"reply\":\"x\",\"options\":[],\"finished\":false,\"stage\":\"ACTIVE\"}", MessageResult.class);

        assertThat(old.getPayload()).isEmpty();
    }

    @Test
    void pendingQuestionKeepsItsJsonFieldsAndSurvivesRoundTrip() throws Exception {
        Map<String, Object> context = new HashMap<>();
        context.put("fragment", "цвет стен");
        context.put("candidates", List.of("S1", "S2"));
        PendingQuestion question = new PendingQuestion("choose_step", "Какой шаг?", List.of(new OptionView("S1", "Тип")), 2, 1, context);

        assertThat(fieldNames(tree(question))).containsExactlyInAnyOrder("kind", "text", "options", "itemIndex", "attempts", "context");
        assertThat(JsonUtils.fromJson(JsonUtils.toJson(question), PendingQuestion.class)).isEqualTo(question);
    }

    @Test
    void suspendedLoopKeepsItsJsonFieldsAndSurvivesRoundTrip() throws Exception {
        SuspendedLoop loop = new SuspendedLoop(UUID.randomUUID(), List.of("write", "summarize"));

        assertThat(fieldNames(tree(loop))).containsExactlyInAnyOrder("ownerMessageId", "afterSteps");
        assertThat(JsonUtils.fromJson(JsonUtils.toJson(loop), SuspendedLoop.class)).isEqualTo(loop);
    }

    @Test
    void stepCommandEventKeepsItsJsonFieldsAndSurvivesRoundTrip() throws Exception {
        StepCommandEvent event = new StepCommandEvent(UUID.randomUUID(), UUID.randomUUID(), 3, -1, "detect_intent", 2);

        assertThat(fieldNames(tree(event))).containsExactlyInAnyOrder("messageId", "sessionId", "stepIndex", "itemIndex", "stepName", "attempt");
        assertThat(JsonUtils.fromJson(JsonUtils.toJson(event), StepCommandEvent.class)).isEqualTo(event);
    }

    /** Spring Cloud Stream читает команду своим ObjectMapper, у которого нет модуля имён параметров. */
    @Test
    void stepCommandEventIsReadBackByAPlainObjectMapper() throws Exception {
        StepCommandEvent event = new StepCommandEvent(UUID.randomUUID(), UUID.randomUUID(), 1, 2, "write", 3);

        assertThat(READER.readValue(JsonUtils.toJson(event), StepCommandEvent.class)).isEqualTo(event);
    }

    @Test
    void partIsStoredAsLoopItemPayloadAndReadBackIgnoringUnknownFields() {
        Part part = Part.of("толщина основания 40", "толщина основания", null, "40", false).withAttempts(1);

        Map<String, Object> payload = part.toPayload();

        assertThat(payload).containsOnlyKeys("fragment", "stepMention", "groupMention", "value", "changeExisting", "stepId", "attempts");
        assertThat(Part.fromPayload(payload)).isEqualTo(part);
        payload.put("лишнее поле", "игнорируется");
        assertThat(Part.fromPayload(payload)).isEqualTo(part);
    }

    @Test
    void catalogGroupsAndStepsSurviveTheStateRoundTrip() {
        Step select = new Step("st-2", "g-1", "Крыльцо", "Тип покрытия", AnswerType.SELECT, null, List.of("Плитка", "Бетон"));
        Step number = new Step("st-1", "g-1", "Крыльцо", "Толщина", AnswerType.NUMBER, "мм", List.of());
        List<Group> groups = List.of(new Group("g-1", "Крыльцо", List.of(select, number)));

        Catalog restored = Catalog.fromState(new Catalog(groups).toState());

        assertThat(restored.groups()).isEqualTo(groups);
        assertThat(restored.step("st-2")).isEqualTo(select);
    }

    // ------------------------------------------------------------------ значения равны по содержимому

    @Test
    void valuesWithSameContentAreEqualAndHaveSameHashCode() {
        assertThat(new OptionView("a", "A")).isEqualTo(new OptionView("a", "A")).hasSameHashCodeAs(new OptionView("a", "A"));
        assertThat(new OptionView("a", "A")).isNotEqualTo(new OptionView("a", "B"));
        assertThat(Transition.stay()).isEqualTo(Transition.stay());
        assertThat(Transition.complete(Scope.TASK)).isEqualTo(Transition.complete(Scope.TASK)).isNotEqualTo(Transition.complete(Scope.STAGE));
        assertThat(ExitDecision.blocked("нельзя")).isEqualTo(ExitDecision.blocked("нельзя")).isNotEqualTo(ExitDecision.allowed());
        assertThat(StepOutcome.negative("unknown_step")).isEqualTo(StepOutcome.negative("unknown_step", Map.of()));
    }

    // ------------------------------------------------------------------ неизменяемость и подстановка пустых значений

    @Test
    void valuesCopyTheirCollectionsSoLaterChangesOfTheSourceDoNotLeakIn() {
        List<OptionView> source = new ArrayList<>(List.of(new OptionView("a", "A")));
        Map<String, Object> payloadSource = new HashMap<>(Map.of("a", 1));
        MessageResult result = new MessageResult("x", source, false, "ACTIVE", null, payloadSource);
        source.add(new OptionView("b", "B"));
        payloadSource.put("b", 2);

        assertThat(result).isEqualTo(new MessageResult("x", List.of(new OptionView("a", "A")), false, "ACTIVE", null, Map.of("a", 1)));
    }

    @Test
    void branchResultsCarryAnOptionalPayloadForTheClient() {
        assertThat(BranchResult.reply("x", List.of(), Map.of("k", 1)).getPayload()).isEqualTo(Map.of("k", 1));
        assertThat(BranchResult.clarify("kind", "x", List.of(), Map.of(), Map.of("k", 1)).getPayload()).isEqualTo(Map.of("k", 1));
        assertThat(BranchResult.reply("x").getPayload()).isEmpty();
    }

    @Test
    void missingCollectionsBecomeEmptyOnes() {
        assertThat(new MessageResult("x", null, false, "ACTIVE", null, null)).isEqualTo(new MessageResult("x", List.of(), false, "ACTIVE", null, Map.of()));
        assertThat(BranchResult.reply("x", null, null)).isEqualTo(BranchResult.reply("x"));
        assertThat(new SuspendedLoop(null, null)).isEqualTo(new SuspendedLoop(null, List.of()));
        assertThat(StepOutcome.ok(null)).isEqualTo(StepOutcome.ok());
        assertThat(ClarificationResult.skip(null)).isEqualTo(ClarificationResult.skip(Map.of()));
    }

    @Test
    void loopItemAndPendingQuestionAcceptNullValuesInsideMaps() {
        Map<String, Object> withNull = new HashMap<>();
        withNull.put("stepId", null);

        assertThat(new LoopItem("part", withNull)).isEqualTo(new LoopItem("part", withNull));
        assertThat(new PendingQuestion("k", "t", null, 0, 0, withNull)).isEqualTo(new PendingQuestion("k", "t", List.of(), 0, 0, withNull));
    }

    @Test
    void withMethodsReturnChangedCopiesAndLeaveTheOriginalUntouched() {
        PendingQuestion original = new PendingQuestion("k", "t", List.of(), 1, 0, Map.of());

        PendingQuestion changed = original.withAttempts(2).withText("новый текст");

        assertThat(changed).isEqualTo(new PendingQuestion("k", "новый текст", List.of(), 1, 2, Map.of()));
        assertThat(original).isEqualTo(new PendingQuestion("k", "t", List.of(), 1, 0, Map.of()));
    }
}
