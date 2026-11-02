package ru.sbrf.cpri.agent;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.support.AbstractAgentTest;
import ru.sbrf.cpri.agent.support.FakeInspections;

/** Заполнение обследования по новой концепции: этапы, цикл по частям, уточнение, подтверждение завершения. */
class InspectionDialogFlowTest extends AbstractAgentTest {

    @Test
    void firstMessageSelectsInspectionAndAutoCompletesFirstStage() throws Exception {
        Chat chat = startChat("Начинаю обследование Крыльцо");

        assertThat(chat.last.get("status").asText()).isEqualTo("DONE");
        assertThat(chat.reply()).isEqualTo("Начинаем обследование «Крыльцо». Уже заполнено шагов: 0 из 4. Называйте шаги и значения в свободном порядке.");
        assertThat(chat.stage()).isEqualTo("ACTIVE");
        assertThat(chat.stepNames()).containsExactly("detect_intent", "select_inspection", "load_catalog");
        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("fill");
        assertThat(chat.sessionRow().get("busy").asBoolean()).isFalse();
    }

    @Test
    void resumedInspectionReportsAlreadyFilledSteps() throws Exception {
        inspections.preset(FakeInspections.COMMENT, "ранее записано");

        Chat chat = startChat("Начинаю обследование Крыльцо");

        assertThat(chat.reply()).startsWith("Продолжаем обследование «Крыльцо». Уже заполнено шагов: 1 из 4.");
    }

    @Test
    void unknownInspectionKeepsFirstStageAndListsAvailableOnes() throws Exception {
        llm.on("select_inspection", Map.of("inspection", "unclear"));

        Chat chat = startChat("Начинаю какое-то обследование");

        assertThat(chat.reply()).isEqualTo("Не понял, какое обследование вы имеете в виду. Доступные: Крыльцо.");
        assertThat(chat.last.at("/result/options/0/label").asText()).isEqualTo("Крыльцо");
        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("select_inspection");
        assertThat(chat.stepNames()).doesNotContain("load_catalog");
    }

    @Test
    void finishIsBlockedUntilInspectionIsChosen() throws Exception {
        llm.on("select_inspection", Map.of("inspection", "unclear"));
        Chat chat = startChat("привет");
        llm.on("detect_intent", Map.of("intent", "finish_task"));

        chat.say("завершить");

        assertThat(chat.reply()).isEqualTo("Сначала назовите обследование, которое хотите заполнять.");
        assertThat(chat.stage()).isEqualTo("ACTIVE");
        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("select_inspection");
    }

    @Test
    void dictatedValueIsWrittenToInspectionsServiceWithIdempotencyKey() throws Exception {
        Chat chat = startFilling();
        modelStructures(part("толщина основания 40", "толщина основания", "40"));
        modelMatchesSteps("S1");

        chat.say("толщина основания 40");

        assertThat(inspections.answers()).containsEntry(FakeInspections.BASE_THICKNESS, "40");
        assertThat(inspections.putLog()).singleElement().asString().startsWith("st-1=40 [" + chat.last.get("messageId").asText() + ":2:0]");
        assertThat(chat.reply()).contains("Записал:").contains("Укажите толщину основания: 40")
                .contains("В группе «Крыльцо» не заполнено: Тип покрытия; Комментарий.");
        assertThat(chat.stepNames()).containsExactly("detect_intent", "structure_split", "resolve_step", "resolve_value", "write", "summarize");
        assertThat(chat.last.get("steps").get(2).get("item").asInt()).isEqualTo(1);
        assertThat(chat.last.get("steps").get(2).get("of").asInt()).isEqualTo(1);
    }

    @Test
    @SuppressWarnings("unchecked")
    void questionAboutOptionsIsAnsweredWithoutWritingAnything() throws Exception {
        Chat chat = startFilling();
        llm.on("detect_intent", Map.of("intent", "question", "question", "options"));
        llm.on("extract_asked_step", Map.of("step", "тип покрытия"));
        modelMatchesSteps("S2");

        chat.say("Какие есть варианты у типа покрытия?");

        assertThat(chat.last.get("status").asText()).isEqualTo("DONE");
        assertThat(chat.reply()).isEqualTo("Для шага «Тип покрытия» (группа «Крыльцо») варианты: Плитка; Бетон.");
        assertThat(chat.stepNames()).containsExactly("detect_intent", "step_options");
        assertThat(inspections.answers()).isEmpty();
        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("fill");
        var detect = llm.calls().stream().filter(c -> c.getFunction().getName().equals("detect_intent")).reduce((a, b) -> b).orElseThrow();
        Map<String, Object> question = (Map<String, Object>) ((Map<String, Object>) detect.getFunction().getParameters().get("properties")).get("question");
        assertThat((List<String>) question.get("enum")).containsExactly("options");
    }

    @Test
    void severalPartsAreProcessedOneByOneInOrder() throws Exception {
        Chat chat = startFilling();
        modelStructures(part("толщина 40", "толщина основания", "40"), part("комментарий всё хорошо", "комментарий", "всё хорошо"));
        llm.on("match_steps", call -> Map.of("step_ids", List.of(call.getUserText().contains("толщина") ? "S1" : "S3")));
        llm.on("match_value", Map.of("results", List.of(Map.of("step_id", "S1", "value", "всё хорошо"))));

        chat.say("толщина 40, комментарий всё хорошо");

        assertThat(inspections.answers()).containsEntry("st-1", "40").containsEntry("st-3", "всё хорошо");
        List<String> writes = chat.last.get("steps").findValuesAsText("name").stream().filter("write"::equals).toList();
        assertThat(writes).hasSize(2);
        assertThat(chat.last.get("steps").get(chat.last.get("steps").size() - 2).get("item").asInt()).isEqualTo(2);
    }

    @Test
    void unknownStepStartsClarificationAndKeepsLoopSuspended() throws Exception {
        Chat chat = startFilling();
        modelStructures(part("комментарий ок", "комментарий", "ок"), part("цвет стен синий", "цвет стен", "синий"));
        llm.on("match_steps", call -> Map.of("step_ids", call.getUserText().contains("цвет") ? List.of() : List.of("S3")));
        llm.on("match_value", Map.of("results", List.of(Map.of("step_id", "S1", "value", "ок"))));

        chat.say("комментарий ок, цвет стен синий");

        assertThat(chat.last.get("status").asText()).isEqualTo("DONE");
        assertThat(chat.reply()).contains("Записал:").contains("Комментарий: ок").contains("Не нашёл шаг «цвет стен»");
        assertThat(chat.last.at("/result/pendingQuestion").asText()).contains("Не нашёл шаг");
        assertThat(inspections.answers()).containsOnlyKeys("st-3");
        assertThat(chat.last.get("steps").findValuesAsText("status")).contains("AWAITING_CLARIFICATION");
        assertThat(chat.sessionRow().get("busy").asBoolean()).isFalse();
    }

    @Test
    void misrecognizedStepNameOffersSimilarStepsAndTheChosenOneGetsTheDictatedValue() throws Exception {
        Chat chat = startFilling();
        modelStructures(part("толшина основы 40", "толшина основы", "40"));
        modelMatchesSteps();
        llm.on("suggest_steps", Map.of("step_ids", List.of("S1")));

        chat.say("толшина основы 40");

        assertThat(chat.reply()).contains("Не уверен, какой шаг вы имели в виду под «толшина основы»").contains("Укажите толщину основания");
        assertThat(chat.reply()).doesNotContain("Не нашёл шаг");
        assertThat(chat.last.at("/result/options/0/label").asText()).contains("Укажите толщину основания");
        assertThat(inspections.answers()).isEmpty();
        llm.on("interpret_reply", Map.of("action", "choose", "step_id", "S1"));

        chat.say("первый");

        assertThat(chat.last.get("status").asText()).isEqualTo("DONE");
        assertThat(inspections.answers()).containsEntry(FakeInspections.BASE_THICKNESS, "40");
        assertThat(chat.reply()).contains("Записал:").contains("Укажите толщину основания: 40");
    }

    @Test
    void stepNothingIsSimilarToStillGetsThePlainNotFoundQuestion() throws Exception {
        Chat chat = startFilling();
        modelStructures(part("давай дерево", "дерево", "да"));
        modelMatchesSteps();
        llm.on("suggest_steps", Map.of("step_ids", List.of()));

        chat.say("давай дерево");

        assertThat(chat.reply()).contains("Не нашёл шаг «дерево». Назовите, пожалуйста, шаг точнее.");
        assertThat(chat.last.at("/result/options").size()).isZero();
    }

    @Test
    void explicitSkipDropsTheItemAndTheLoopFinishes() throws Exception {
        Chat chat = startFilling();
        modelStructures(part("цвет стен синий", "цвет стен", "синий"));
        modelMatchesSteps();
        chat.say("цвет стен синий");
        assertThat(chat.reply()).contains("Не нашёл шаг «цвет стен»");
        llm.on("interpret_reply", Map.of("action", "skip"));

        chat.say("пропусти");

        assertThat(chat.last.get("status").asText()).isEqualTo("DONE");
        assertThat(chat.reply()).contains("Пропустил: «цвет стен синий»");
        assertThat(chat.stepNames()).containsSubsequence("detect_intent", "resolve_clarification", "summarize");
        assertThat(chat.last.at("/result/pendingQuestion").isMissingNode()).isTrue();
        assertThat(inspections.answers()).isEmpty();
    }

    @Test
    void answerToClarificationReprocessesTheItemAndContinuesTheLoop() throws Exception {
        Chat chat = startFilling();
        modelStructures(part("цвет стен синий", "цвет стен", "синий"), part("комментарий ок", "комментарий", "ок"));
        llm.on("match_steps", call -> Map.of("step_ids", call.getUserText().contains("комментарий") ? List.of("S3") : List.of()));
        llm.on("match_value", Map.of("results", List.of(Map.of("step_id", "S1", "value", "ок"))));
        chat.say("цвет стен синий, комментарий ок");
        assertThat(chat.reply()).contains("Не нашёл шаг «цвет стен»");
        assertThat(inspections.answers()).isEmpty();
        // Пользователь называет шаг по-другому: часть обрабатывается заново, затем идёт следующая.
        llm.on("interpret_reply", Map.of("action", "rename", "step", "комментарий", "value", "синий"));

        chat.say("я имел в виду комментарий");

        assertThat(chat.last.get("status").asText()).isEqualTo("DONE");
        assertThat(inspections.answers()).containsEntry("st-3", "ок");
        assertThat(chat.reply()).contains("Записал:");
    }

    @Test
    void unrelatedReplyKeepsClarificationAndAfterTwoRetriesOffersSkip() throws Exception {
        Chat chat = startFilling();
        modelStructures(part("цвет стен синий", "цвет стен", "синий"), part("комментарий ок", "комментарий", "ок"));
        llm.on("match_steps", call -> Map.of("step_ids", call.getUserText().contains("комментарий") ? List.of("S3") : List.of()));
        llm.on("match_value", Map.of("results", List.of(Map.of("step_id", "S1", "value", "ок"))));
        chat.say("цвет стен синий, комментарий ок");
        // Ответ не про вопрос, даже если это продиктованные значения: до явного пропуска к следующим заполнениям не перейти.
        llm.on("interpret_reply", Map.of("action", "unclear"));

        chat.say("толщина основания 40");
        assertThat(chat.reply()).contains("Не нашёл шаг «цвет стен»").doesNotContain("можно пропустить");
        assertThat(inspections.answers()).doesNotContainKey("st-1");

        chat.say("не знаю");
        assertThat(chat.reply()).contains("Не нашёл шаг «цвет стен»").contains("этот пункт можно пропустить");
        assertThat(chat.stepNames()).doesNotContain("structure_split");
        assertThat(inspections.answers()).doesNotContainKey("st-3");
    }

    @Test
    void questionAboutValueTypeIsAskedWithOptionsAndAnsweredByValue() throws Exception {
        Chat chat = startFilling();
        modelStructures(part("покрытие паркет", "тип покрытия", "паркет"));
        modelMatchesSteps("S2");
        llm.on("match_option", Map.of("option", "unclear"));
        chat.say("покрытие паркет");
        assertThat(chat.reply()).contains("Значение «паркет» не подходит").contains("Плитка; Бетон");
        assertThat(chat.last.at("/result/options/0/label").asText()).isEqualTo("Плитка");
        llm.on("interpret_reply", Map.of("action", "value", "value", "бетон"));
        llm.on("match_option", Map.of("option", "Бетон"));

        chat.say("бетон");

        assertThat(inspections.answers()).containsEntry("st-2", "Бетон");
    }

    @Test
    void completedGroupAsksConfirmationAndYesFinishesTheTask() throws Exception {
        Chat chat = startFilling();
        inspections.preset(FakeInspections.COATING, "Плитка");
        inspections.preset(FakeInspections.COMMENT, "ок");
        // Состояние сессии знает только о том, что записано через агента, поэтому заполняем все три шага группы за один раз.
        inspections.reset();
        Chat fresh = startFilling();
        modelStructures(part("толщина 40", "толщина основания", "40"), part("покрытие плитка", "тип покрытия", "плитка"),
                part("комментарий ок", "комментарий", "ок"));
        llm.on("match_steps", call -> Map.of("step_ids", List.of(call.getUserText().contains("толщин") ? "S1"
                : call.getUserText().contains("покрыт") ? "S2" : "S3")));
        llm.on("match_option", Map.of("option", "Плитка"));
        llm.on("match_value", Map.of("results", List.of(Map.of("step_id", "S1", "value", "ок"))));

        fresh.say("толщина 40, покрытие плитка, комментарий ок");

        assertThat(fresh.stage()).isEqualTo("AWAITING_CONFIRMATION");
        assertThat(fresh.reply()).contains("Группа «Крыльцо» заполнена полностью. Завершить обследование?");
        llm.on("detect_intent", Map.of("intent", "confirm"));

        fresh.say("да");

        assertThat(fresh.last.at("/result/finished").asBoolean()).isTrue();
        assertThat(fresh.stage()).isEqualTo("FINISHED");
        assertThat(fresh.reply()).isEqualTo("Спасибо! За эту сессию сохранил 3 ответа для обследования «Крыльцо». Обследование завершено.");
        assertThat(fresh.sendStatus("ещё")).isEqualTo(410);
        assertThat(chat.sessionId).isNotEqualTo(fresh.sessionId);
    }

    @Test
    void declineAfterConfirmationReturnsToActiveStage() throws Exception {
        Chat chat = startFilling();
        modelStructures(part("толщина 40", "толщина основания", "40"), part("покрытие плитка", "тип покрытия", "плитка"),
                part("комментарий ок", "комментарий", "ок"));
        llm.on("match_steps", call -> Map.of("step_ids", List.of(call.getUserText().contains("толщин") ? "S1"
                : call.getUserText().contains("покрыт") ? "S2" : "S3")));
        llm.on("match_option", Map.of("option", "Плитка"));
        llm.on("match_value", Map.of("results", List.of(Map.of("step_id", "S1", "value", "ок"))));
        chat.say("толщина 40, покрытие плитка, комментарий ок");
        assertThat(chat.stage()).isEqualTo("AWAITING_CONFIRMATION");
        llm.on("detect_intent", Map.of("intent", "decline"));

        chat.say("нет, продолжаем");

        assertThat(chat.reply()).isEqualTo("Хорошо, продолжаем. Называйте следующие шаги и значения.");
        assertThat(chat.stage()).isEqualTo("ACTIVE");
        assertThat(chat.sessionRow().get("stageState").asText()).isEqualTo("ACTIVE");
    }

    @Test
    void finishOnRequestIsAlwaysAllowedAtFillingStage() throws Exception {
        Chat chat = startFilling();
        llm.on("detect_intent", Map.of("intent", "finish_task"));

        chat.say("завершить обследование");

        assertThat(chat.last.at("/result/finished").asBoolean()).isTrue();
        assertThat(chat.reply()).startsWith("Спасибо! За эту сессию сохранил 0 ответов для обследования «Крыльцо».");
        assertThat(chat.stepNames()).containsExactly("detect_intent", "finish_inspection");
        JsonNode row = chat.sessionRow();
        assertThat(row.get("stageState").asText()).isEqualTo("FINISHED");
    }

    @Test
    void messageWithoutStepsGetsPlainAnswerAndNoLoop() throws Exception {
        Chat chat = startFilling();
        llm.on("structure_message", Map.of("items", List.of()));
        llm.on("find_missed", Map.of("missed", List.of()));

        chat.say("привет");

        assertThat(chat.reply()).isEqualTo("Не нашёл в сообщении шагов и значений. Назовите, пожалуйста, шаг и его значение.");
        // Шаг после негативного исхода не выполняется: в ответе он виден как пропущенный.
        assertThat(chat.stepNames()).containsExactly("detect_intent", "structure_split", "summarize");
        assertThat(chat.last.get("steps").get(2).get("status").asText()).isEqualTo("SKIPPED");
    }
}
