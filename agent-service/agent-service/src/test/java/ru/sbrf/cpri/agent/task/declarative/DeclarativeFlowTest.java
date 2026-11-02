package ru.sbrf.cpri.agent.task.declarative;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import ru.sbrf.cpri.agent.support.AbstractAgentTest;
import ru.sbrf.cpri.agent.support.DeclarativeTaskConfig;
import ru.sbrf.cpri.agent.support.FakeVisits;

/**
 * Типовая задача VISIT, описанная только полями: сбор данных по одному и разом, зависимые поля, варианты из основного сервиса,
 * уточнение, подтверждение, действие этапа, вопросы и данные для будущих этапов (acceptEarly).
 */
@Import(DeclarativeTaskConfig.class)
class DeclarativeFlowTest extends AbstractAgentTest {

    @Autowired
    private FakeVisits visits;
    @BeforeEach
    void chooseVisitTask() {
        visits.reset();
        llm.on("select_task", Map.of("task", DeclarativeTaskConfig.TASK_ID));
        llm.on("extract_fields", Map.of());
        llm.on("match_option", Map.of("option", "none"));
    }

    // ---------------------------------------------------------------- вспомогательное

    private void extracts(Object... keyValues) {
        Map<String, Object> args = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            args.put((String) keyValues[i], keyValues[i + 1]);
        }
        llm.on("extract_fields", args);
    }

    private Map<String, Object> data(Chat chat) throws Exception {
        String raw = jdbc.queryForObject("select data from agent.session_state where session_id = ?", String.class, chat.sessionId);
        return json.readValue(raw, new TypeReference<>() {
        });
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> stageData(Chat chat, String stage) throws Exception {
        return (Map<String, Object>) data(chat).getOrDefault(stage, Map.of());
    }

    private static String idOf(Map<String, Object> stageData, String field) {
        return stageData.get(field) instanceof Map<?, ?> value ? String.valueOf(value.get("id")) : null;
    }

    private List<String> optionLabels(Chat chat) {
        return chat.last.at("/result/options").findValuesAsText("label");
    }

    /** Сессия на втором этапе: дом и квартира названы. */
    private Chat startAtVisitStage() throws Exception {
        extracts("house", "Ленина, 12", "apartment", "кв. 5");
        Chat chat = startChat("Вызовите мастера: Ленина 12, квартира 5");
        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("visit");
        extracts();
        return chat;
    }

    /** Сессия ждёт подтверждения заявки: все обязательные поля двух этапов заполнены. */
    private Chat startAwaitingConfirmation() throws Exception {
        Chat chat = startAtVisitStage();
        extracts("phone", "8-900", "time", "10:00");
        chat.say("телефон 8-900, на 10:00");
        assertThat(chat.stage()).isEqualTo("AWAITING_CONFIRMATION");
        extracts();
        return chat;
    }

    // ---------------------------------------------------------------- сбор данных

    @Test
    void firstMessageWithoutDataAsksForTheFirstFieldWithOptionsFromTheMainService() throws Exception {
        Chat chat = startChat("Хочу вызвать мастера");

        assertThat(chat.reply()).isEqualTo("Выберите: дом.");
        assertThat(optionLabels(chat)).containsExactly("Ленина, 12", "Мира, 14");
        assertThat(chat.stepNames()).containsExactly("detect_intent", "extract_fields", "settle_pending", "field_reply");
        assertThat(chat.stage()).isEqualTo("ACTIVE");
    }

    @Test
    void nextFieldIsAskedWithOptionsOfTheValueJustEntered() throws Exception {
        Chat chat = startChat("Хочу вызвать мастера");
        extracts("house", "Ленина, 12");

        chat.say("Ленина, 12");

        assertThat(chat.reply()).isEqualTo("Записал: дом — Ленина, 12. Выберите: квартира.");
        assertThat(optionLabels(chat)).containsExactly("кв. 1", "кв. 2", "кв. 5");
        assertThat(chat.stepNames()).containsExactly("detect_intent", "extract_fields", "resolve_field", "settle_pending", "field_reply");
        assertThat(idOf(stageData(chat, "address"), "house")).isEqualTo("h12");
        assertThat(llm.count("match_option")).as("точное совпадение не требует модели").isZero();
    }

    @Test
    void completedAutoStageMovesOnAndPromptsForTheNextOne() throws Exception {
        Chat chat = startChat("Хочу вызвать мастера");
        extracts("house", "Ленина, 12");
        chat.say("Ленина, 12");
        extracts("apartment", "кв. 5");

        chat.say("кв. 5");

        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("visit");
        assertThat(chat.reply()).startsWith("Записал: квартира — кв. 5.").contains("Этап «Адрес» завершён").contains("Дальше — этап «Визит»").endsWith("Укажите: телефон.");
        assertThat(chat.stepNames()).containsSubsequence("resolve_field", "settle_pending", "field_reply", "enter_next_stage");
    }

    @Test
    void fieldsNamedInOneMessageAreProcessedInDependencyOrder() throws Exception {
        extracts("apartment", "кв. 5", "house", "Ленина, 12");

        Chat chat = startChat("Ленина 12, квартира 5");

        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("visit");
        assertThat(chat.stepNames().stream().filter("resolve_field"::equals)).hasSize(2);
        assertThat(idOf(stageData(chat, "address"), "apartment")).isEqualTo("h12-5");
        assertThat(stageData(chat, "address")).doesNotContainKey("_pending");
    }

    @Test
    void valueWhoseDependencyIsUnknownIsKeptAndCheckedWhenTheDependencyArrives() throws Exception {
        extracts("apartment", "кв. 5");
        Chat chat = startChat("квартира 5");
        assertThat(chat.reply()).contains("«кв. 5» для поля «квартира» проверю, когда укажете: дом").endsWith("Выберите: дом.");
        assertThat(stageData(chat, "address")).containsKey("_pending");
        assertThat(stageData(chat, "address")).doesNotContainKey("apartment");

        extracts("house", "Ленина, 12");
        chat.say("дом Ленина 12");

        assertThat(chat.reply()).startsWith("Записал: дом — Ленина, 12; квартира — кв. 5.");
        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("visit");
        assertThat(idOf(stageData(chat, "address"), "apartment")).isEqualTo("h12-5");
        assertThat(stageData(chat, "address")).doesNotContainKey("_pending");
    }

    @Test
    void modelMatchesAFreeFormValueToAnOptionWhenThereIsNoExactMatch() throws Exception {
        llm.on("match_option", Map.of("option", "O1"));
        extracts("house", "Ленина 12");

        Chat chat = startChat("дом Ленина 12");

        assertThat(chat.reply()).startsWith("Записал: дом — Ленина, 12.");
        assertThat(llm.count("match_option")).isEqualTo(1);
    }

    @Test
    void nothingRecognizedIsReportedOnlyOnceSomethingIsCollected() throws Exception {
        Chat chat = startChat("Хочу вызвать мастера");
        extracts("house", "Ленина, 12");
        chat.say("Ленина, 12");
        extracts();

        chat.say("ну так");

        assertThat(chat.reply()).isEqualTo("Не нашёл в сообщении данных для заполнения. Выберите: квартира.");
    }

    // ---------------------------------------------------------------- уточнения

    @Test
    void valueOutsideTheOptionsAsksToChooseWhatThisMessageAlreadySaved() throws Exception {
        extracts("house", "Ленина, 12", "apartment", "кв. 99");

        Chat chat = startChat("дом Ленина 12, квартира 99");

        assertThat(chat.reply()).startsWith("Записал: дом — Ленина, 12.").contains("Не нашёл «кв. 99» среди вариантов поля «квартира»");
        assertThat(optionLabels(chat)).containsExactly("кв. 1", "кв. 2", "кв. 5");
        assertThat(chat.last.at("/result/pendingQuestion").asText()).isNotBlank();
        assertThat(chat.last.get("status").asText()).isEqualTo("DONE");
        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("address");
    }

    @Test
    void choosingAnOptionAfterTheClarificationContinuesWithoutTheModel() throws Exception {
        extracts("house", "Ленина, 12", "apartment", "кв. 99");
        Chat chat = startChat("дом Ленина 12, квартира 99");

        chat.say("кв. 5");

        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("visit");
        assertThat(idOf(stageData(chat, "address"), "apartment")).isEqualTo("h12-5");
        assertThat(llm.count("interpret_option_reply")).isZero();
    }

    @Test
    void modelUnderstandsAFreeFormAnswerToTheClarification() throws Exception {
        extracts("house", "Ленина, 12", "apartment", "кв. 99");
        Chat chat = startChat("дом Ленина 12, квартира 99");
        llm.on("interpret_option_reply", Map.of("action", "choose", "option", "O2"));

        chat.say("пятую давайте... то есть вторую");

        assertThat(idOf(stageData(chat, "address"), "apartment")).isEqualTo("h12-2");
    }

    @Test
    void skippingTheClarificationLeavesTheFieldEmptyAndAsksAgain() throws Exception {
        extracts("house", "Ленина, 12", "apartment", "кв. 99");
        Chat chat = startChat("дом Ленина 12, квартира 99");
        llm.on("interpret_option_reply", Map.of("action", "skip"));

        chat.say("пропусти");

        assertThat(chat.reply()).isEqualTo("Выберите: квартира.");
        assertThat(stageData(chat, "address")).doesNotContainKey("apartment");
        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("address");
    }

    @Test
    void unclearAnswerRepeatsTheQuestionAndOffersToSkipAfterTwoRounds() throws Exception {
        extracts("house", "Ленина, 12", "apartment", "кв. 99");
        Chat chat = startChat("дом Ленина 12, квартира 99");
        llm.on("interpret_option_reply", Map.of("action", "unclear"));

        chat.say("ээ");
        assertThat(chat.reply()).contains("Не нашёл «кв. 99»").doesNotContain("пропустить");
        chat.say("не знаю");

        assertThat(chat.reply()).contains("Не нашёл «кв. 99»").contains("пропустить");
        assertThat(optionLabels(chat)).containsExactly("кв. 1", "кв. 2", "кв. 5");
    }

    @Test
    void numberFieldAsksForANumberAndTakesTheCorrectedAnswer() throws Exception {
        Chat chat = startAtVisitStage();
        extracts("rooms", "много");

        chat.say("комнат много");
        assertThat(chat.reply()).contains("Для поля «число комнат» нужно число. «много» — не число.");
        llm.on("interpret_option_reply", Map.of("action", "value", "value", "3"));
        chat.say("три");

        assertThat(idOf(stageData(chat, "visit"), "rooms")).isEqualTo("3");
    }

    // ---------------------------------------------------------------- acceptEarly

    @Test
    void extractionSchemaHoldsCurrentStageFieldsAndMarkedFieldsOfLaterStagesOnly() throws Exception {
        startChat("Хочу вызвать мастера");

        assertThat(extractSchema(0)).containsExactlyInAnyOrder("house", "apartment", "phone", "rooms", "master");
    }

    @Test
    void afterTheStageChangesTheSchemaFollowsTheNewCurrentStage() throws Exception {
        startAtVisitStage().say("ещё что-то");

        assertThat(extractSchema(1)).containsExactlyInAnyOrder("phone", "time", "rooms", "master", "comment");
    }

    @SuppressWarnings("unchecked")
    private List<String> extractSchema(int callIndex) {
        var call = llm.calls().stream().filter(c -> c.getFunction().getName().equals("extract_fields")).skip(callIndex).findFirst().orElseThrow();
        return List.copyOf(((Map<String, Object>) call.getFunction().getParameters().get("properties")).keySet());
    }

    @Test
    void earlyValueIsStoredUnderItsOwnStageBeforeThatStageStarts() throws Exception {
        extracts("house", "Ленина, 12", "phone", "8-900");

        Chat chat = startChat("дом Ленина 12, мой телефон 8-900");

        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("address");
        assertThat(idOf(stageData(chat, "visit"), "phone")).isEqualTo("8-900");
        assertThat(chat.reply()).startsWith("Записал: дом — Ленина, 12; телефон — 8-900 (для этапа «Визит»).").endsWith("Выберите: квартира.");
    }

    @Test
    void whenTheStageArrivesTheEarlyFieldIsNotAskedAgain() throws Exception {
        extracts("house", "Ленина, 12", "phone", "8-900");
        Chat chat = startChat("дом Ленина 12, мой телефон 8-900");
        extracts("apartment", "кв. 5");

        chat.say("кв. 5");

        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("visit");
        assertThat(chat.reply()).contains("Уже введено: телефон — 8-900.").endsWith("Выберите: время визита.").doesNotContain("Укажите: телефон");
        assertThat(optionLabels(chat)).containsExactly("10:00", "14:00");
    }

    @Test
    void fieldWithoutTheMarkIsNotAcceptedEarlyEvenIfTheModelReturnsIt() throws Exception {
        extracts("house", "Ленина, 12", "time", "10:00");

        Chat chat = startChat("дом Ленина 12, на 10:00");

        assertThat(stageData(chat, "visit")).doesNotContainKey("time");
        assertThat(chat.reply()).doesNotContain("10:00");
    }

    @Test
    void earlyValueWhoseDependencyIsOnTheLaterStageWaitsForItThere() throws Exception {
        extracts("house", "Ленина, 12", "apartment", "кв. 5", "master", "Иван");
        Chat chat = startChat("дом Ленина 12, кв. 5, мастер Иван");
        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("visit");
        assertThat(chat.reply()).contains("«Иван» для поля «мастер» проверю, когда укажете: время визита");
        assertThat(stageData(chat, "visit")).containsKey("_pending");

        extracts("phone", "8-900", "time", "10:00");
        chat.say("телефон 8-900, время 10:00");

        assertThat(idOf(stageData(chat, "visit"), "master")).isEqualTo("m-Иван");
        assertThat(stageData(chat, "visit")).doesNotContainKey("_pending");
        assertThat(chat.reply()).startsWith("Записал: телефон — 8-900; время визита — 10:00; мастер — Иван.");
    }

    @Test
    void earlyValueThatTurnsOutWrongIsDroppedWithANoticeAndCanBeEnteredAgain() throws Exception {
        extracts("house", "Ленина, 12", "apartment", "кв. 5", "master", "Фёдор");
        Chat chat = startChat("дом Ленина 12, кв. 5, мастер Фёдор");
        extracts("phone", "8-900", "time", "10:00");

        chat.say("телефон 8-900, время 10:00");

        assertThat(chat.reply()).contains("Значение «Фёдор» не подошло для поля «мастер»");
        assertThat(stageData(chat, "visit")).doesNotContainKeys("master", "_pending");
    }

    @Test
    void whenEarlyValuesCoverTheWholeNextStageItCompletesOnTheNextMessage() throws Exception {
        llm.on("select_task", Map.of("task", DeclarativeTaskConfig.FORM_TASK_ID));
        extracts("x", "1", "y", "2");

        Chat chat = startChat("первое 1, второе 2");

        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("second");
        assertThat(chat.last.at("/result/finished").asBoolean()).isFalse();
        assertThat(chat.reply()).contains("Уже введено: второе значение — 2.").endsWith("Все данные этапа «Второй» уже введены. Напишите «дальше» или поправьте данные.");
        extracts();

        chat.say("дальше");

        assertThat(chat.last.at("/result/finished").asBoolean()).isTrue();
        assertThat(chat.reply()).isEqualTo("Этап «Второй» завершён.");
    }

    // ---------------------------------------------------------------- подтверждение и действие

    @Test
    void completedStageAsksForConfirmationAndDoesNothingBeforeTheYes() throws Exception {
        Chat chat = startAwaitingConfirmation();

        assertThat(chat.reply()).contains("Данные этапа «Визит»: телефон — 8-900; время визита — 10:00.").endsWith("Выполнить? Напишите «да» или поправьте данные.");
        assertThat(chat.last.at("/result/pendingQuestion").asText()).isNotBlank();
        assertThat(visits.created()).isEmpty();
    }

    @Test
    void confirmationRunsTheRequestsWithTheCollectedValuesAndReportsTheResult() throws Exception {
        Chat chat = startAwaitingConfirmation();
        llm.on("detect_intent", Map.of("intent", "confirm"));

        chat.say("да");

        assertThat(chat.reply()).isEqualTo("Заявка №1 создана: Ленина, 12, кв. 5, 10:00, тел. 8-900");
        assertThat(chat.last.at("/result/finished").asBoolean()).isTrue();
        assertThat(chat.stepNames()).containsExactly("detect_intent", "visit.create_visit", "compose_result");
        assertThat(visits.created()).hasSize(1);
        assertThat(visits.created().get(0)).containsEntry("house", "h12").containsEntry("apartment", "h12-5").containsEntry("phone", "8-900")
                .containsEntry("time", "s10").containsEntry("user", USER);
        assertThat(visits.keys()).hasSize(1).allSatisfy(key -> assertThat(key).isNotBlank());
    }

    @Test
    void declineReturnsToTheDialogAndNewDataAsksForConfirmationAgain() throws Exception {
        Chat chat = startAwaitingConfirmation();
        llm.on("detect_intent", Map.of("intent", "decline"));
        chat.say("нет");
        assertThat(chat.reply()).isEqualTo("Хорошо, продолжаем. Что поправить?");
        assertThat(chat.stage()).isEqualTo("ACTIVE");
        llm.on("detect_intent", Map.of("intent", "dialog"));
        extracts("time", "14:00");

        chat.say("лучше на 14:00");

        assertThat(chat.stage()).isEqualTo("AWAITING_CONFIRMATION");
        assertThat(chat.reply()).contains("время визита — 14:00");
        assertThat(visits.created()).isEmpty();
    }

    @Test
    void changingAFieldClearsTheFieldsThatDependOnIt() throws Exception {
        Chat chat = startAtVisitStage();
        extracts("time", "10:00", "master", "Иван");
        chat.say("время 10:00, мастер Иван");
        assertThat(idOf(stageData(chat, "visit"), "master")).isEqualTo("m-Иван");
        extracts("time", "14:00");

        chat.say("давайте на 14:00");

        assertThat(idOf(stageData(chat, "visit"), "time")).isEqualTo("s14");
        assertThat(stageData(chat, "visit")).doesNotContainKey("master");
    }

    @Test
    void businessRefusalExplainsTheReasonAndLetsTheUserConfirmAgain() throws Exception {
        Chat chat = startAwaitingConfirmation();
        llm.on("detect_intent", Map.of("intent", "confirm"));
        visits.rejectNext("мастер недоступен");

        chat.say("да");

        assertThat(chat.reply()).contains("Не удалось выполнить: мастер недоступен");
        assertThat(chat.last.get("status").asText()).isEqualTo("DONE");
        assertThat(chat.sessionRow().get("stageState").asText()).isEqualTo("ACTIVE");
        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("visit");
        llm.on("detect_intent", Map.of("intent", "dialog"));
        chat.say("попробуем ещё раз");
        assertThat(chat.stage()).isEqualTo("AWAITING_CONFIRMATION");
        llm.on("detect_intent", Map.of("intent", "confirm"));
        chat.say("да");
        assertThat(chat.reply()).startsWith("Заявка №1 создана");
    }

    @Test
    void technicalFailureRepeatsTheRequestWithTheSameKey() throws Exception {
        Chat chat = startAwaitingConfirmation();
        llm.on("detect_intent", Map.of("intent", "confirm"));
        visits.failTimes(1);

        chat.say("да");

        assertThat(chat.reply()).startsWith("Заявка №1 создана");
        assertThat(visits.keys()).hasSize(2).containsOnly(visits.keys().get(0));
        assertThat(visits.created()).hasSize(1);
    }

    // ---------------------------------------------------------------- выход по просьбе пользователя

    @Test
    void exitIsBlockedWithTheListOfWhatIsMissing() throws Exception {
        llm.on("detect_intent", Map.of("intent", "finish_stage"));

        Chat chat = startChat("завершить");

        assertThat(chat.reply()).isEqualTo("Сначала нужно указать: дом, квартира.");
        assertThat(chat.sessionRow().get("stage").asText()).isEqualTo("address");
    }

    @Test
    void exitIsAllowedOnceRequiredFieldsAreFilledAndRunsTheAction() throws Exception {
        Chat chat = startAwaitingConfirmation();
        llm.on("detect_intent", Map.of("intent", "decline"));
        chat.say("нет");
        llm.on("detect_intent", Map.of("intent", "finish_task"));

        chat.say("завершай");

        assertThat(chat.reply()).startsWith("Заявка №1 создана");
        assertThat(chat.last.at("/result/finished").asBoolean()).isTrue();
    }

    @Test
    void exitIsBlockedWhileTheUserIsAskedToChooseAnOption() throws Exception {
        extracts("house", "Ленина, 12", "apartment", "кв. 99");
        Chat chat = startChat("дом Ленина 12, квартира 99");
        llm.on("detect_intent", Map.of("intent", "finish_task"));

        chat.say("завершить");

        assertThat(chat.reply()).isEqualTo("Сначала ответьте на вопрос или напишите «пропустить».");
    }

    // ---------------------------------------------------------------- вопросы

    @Test
    void questionWithADataSourceIsAnsweredByTheModelFromTheFetchedDataAndChangesNothing() throws Exception {
        Chat chat = startAtVisitStage();
        Map<String, Object> before = data(chat);
        llm.on("detect_intent", Map.of("intent", "question", "question", "apartments"));
        llm.on("compose_answer", Map.of("reply", "В вашем доме квартиры: 1, 2, 5"));

        chat.say("какие квартиры в моём доме?");

        assertThat(chat.reply()).isEqualTo("В вашем доме квартиры: 1, 2, 5");
        assertThat(chat.stepNames()).containsExactly("detect_intent", "fetch_data", "compose_answer");
        assertThat(llm.calls().stream().filter(c -> c.getFunction().getName().equals("compose_answer")).findFirst().orElseThrow().getSystemPrompt())
                .contains("кв. 5", "Говори о себе в мужском роде.");
        assertThat(data(chat)).isEqualTo(before);
    }

    @Test
    void questionParametersAreExtractedFromTheMessageBeforeTheSourceIsAsked() throws Exception {
        Chat chat = startAtVisitStage();
        llm.on("detect_intent", Map.of("intent", "question", "question", "visit_status"));
        llm.on("extract_params", Map.of("number", "17"));
        llm.on("compose_answer", Map.of("reply", "Заявка 17 назначена"));

        chat.say("на когда заявка 17?");

        assertThat(chat.reply()).isEqualTo("Заявка 17 назначена");
        assertThat(chat.stepNames()).containsExactly("detect_intent", "extract_params", "fetch_data", "compose_answer");
        assertThat(llm.calls().stream().filter(c -> c.getFunction().getName().equals("compose_answer")).findFirst().orElseThrow().getSystemPrompt())
                .contains("назначена").contains("17");
    }
}
