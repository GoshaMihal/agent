package ru.sbrf.cpri.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.support.AbstractAgentTest;

/** Сценарий «Отчёт по проектам» целиком: дата, тип, условия, подтверждение, поправки, сводка и завершение задачи. */
class ProjectReportDialogFlowTest extends AbstractAgentTest {

    private static final String ASK_FOR_PARAMS = "Назовите дату отчёта и тип отчёта: Объекты переформатирования, Кассово-инкассаторские центры, "
            + "Объекты реновации или Прочие объекты. Можно добавить значения ключей проектов, например: «город Самара, ТБ Поволжский банк».";
    private static final String CONFIRM = "Строить отчёт с этими параметрами? Ответьте «да» или напишите, что поправить.";

    @BeforeEach
    void projectReportIsChosen() {
        llm.on("select_task", Map.of("task", "PROJECT_REPORT"));
    }

    private static Map<String, Object> term(String value, String key) {
        return Map.of("value", value, "key", key);
    }

    /** K1 — ТБ, K2 — город, K3 — улица (порядок ключей в FakeProjects). */
    @SafeVarargs
    private void modelUnderstandsConditions(Map<String, Object>... terms) {
        llm.on("parse_conditions", Map.of("terms", List.of(terms)));
    }

    /** Что модель достала из сообщения: дата в ISO и код типа; пустая строка и none — не названо. */
    private void modelUnderstandsParams(String date, String type) {
        llm.on("parse_report_params", Map.of("report_date", date, "report_type", type));
    }

    private Chat startWithSamaraAndKazanOnJune30() throws Exception {
        modelUnderstandsConditions(term("Самара", "K2"), term("Казань", "K2"));
        modelUnderstandsParams("2026-06-30", "PEREFORMAT");
        return startChat("Отчёт по проектам: город Самара и Казань, на конец июня, переформатирование");
    }

    private void confirm(Chat chat) throws Exception {
        llm.on("detect_intent", Map.of("intent", "confirm"));
        chat.say("да");
    }

    private long summaryCalls() {
        return projects.calls().stream().filter(c -> c.startsWith("aggregation")).count();
    }

    @Test
    void firstMessageWithoutParametersJustAsksForTheDateAndTheType() throws Exception {
        Chat chat = startChat("Хочу сгенерировать отчёт.");

        assertThat(chat.last.get("status").asText()).isEqualTo("DONE");
        assertThat(chat.reply()).isEqualTo(ASK_FOR_PARAMS);
        assertThat(chat.stage()).isEqualTo("ACTIVE");
        assertThat(chat.last.at("/result/finished").asBoolean()).isFalse();
        assertThat(chat.stepNames()).containsExactly("detect_intent", "map_report_params", "map_conditions", "report_reply");
    }

    @Test
    void everythingInTheFirstMessageIsUnderstoodAndTheUserIsAskedWhetherToBuildTheReport() throws Exception {
        Chat chat = startWithSamaraAndKazanOnJune30();

        assertThat(chat.last.get("status").asText()).isEqualTo("DONE");
        assertThat(chat.reply()).isEqualTo("Понял условия так (подойдёт проект, у которого совпадёт хотя бы одно значение):\n— Город = Самара\n— Город = Казань\n"
                + "Дата отчёта: 30.06.2026.\nТип отчёта: Объекты переформатирования.\n" + CONFIRM);
        assertThat(chat.stage()).isEqualTo("AWAITING_CONFIRMATION");
        assertThat(projects.calls()).containsExactly("keys");
        assertThat(llm.calls().stream().filter(c -> c.getFunction().getName().equals("parse_report_params")).findFirst().orElseThrow().getSystemPrompt())
                .contains("Сегодня 01.11.2026, воскресенье");
    }

    @Test
    void dateAndTypeCanComeInSeparateMessagesAndTheEarlierOneIsKept() throws Exception {
        modelUnderstandsParams("2026-06-30", "none");
        Chat chat = startChat("Отчёт по проектам на 30 июня");
        assertThat(chat.reply()).isEqualTo("Дата отчёта: 30.06.2026.\nНазовите тип отчёта: Объекты переформатирования, Кассово-инкассаторские центры, "
                + "Объекты реновации или Прочие объекты.");
        assertThat(chat.stage()).isEqualTo("ACTIVE");

        modelUnderstandsParams("", "RENOVACIY");
        chat.say("реновации");

        assertThat(chat.reply()).isEqualTo("Дата отчёта: 30.06.2026.\nТип отчёта: Объекты реновации.\nУсловий по ключам нет, отчёт будет по всем проектам.\n" + CONFIRM);
        assertThat(chat.stage()).isEqualTo("AWAITING_CONFIRMATION");
    }

    @Test
    void typeTheModelCouldNotMapIsSaidSoAndAskedAgain() throws Exception {
        modelUnderstandsParams("2026-06-30", "MYSTERY");

        Chat chat = startChat("Отчёт по проектам на 30 июня, мистерия");

        assertThat(chat.reply()).startsWith("Дата отчёта: 30.06.2026.\nНе понял тип «MYSTERY». Назовите тип отчёта: Объекты переформатирования,");
        assertThat(chat.stage()).isEqualTo("ACTIVE");
    }

    @Test
    void confirmationBuildsTheSummaryOfTheFoundProjectsAndFinishesTheTask() throws Exception {
        Chat chat = startWithSamaraAndKazanOnJune30();

        confirm(chat);

        assertThat(chat.last.get("status").asText()).isEqualTo("DONE");
        assertThat(chat.reply()).startsWith("## Отчёт по проектам на 30.06.2026\n\nТип: Объекты переформатирования\nУсловия: Город = Самара; Город = Казань\n")
                .contains("| **ТБ 54 Поволжский банк** | 4 / 3 | {ok:1} / {bad:1} · 67% | {ok:1} / 0 | {ok:1} / {bad:1} · 100% |", "| ГОСБ 8592 Самарское | 3 / 2 |", "| **Итого** | 6 / 5 |")
                .endsWith("Учтены только проекты группы «Исполнение».");
        assertThat(chat.last.at("/result/finished").asBoolean()).isTrue();
        assertThat(chat.last.at("/result/payload/projectIds").toString()).isEqualTo("[\"p1\",\"p2\",\"p3\"]");
        assertThat(chat.stage()).isEqualTo("FINISHED");
        assertThat(chat.stepNames()).containsExactly("detect_intent", "select_projects", "build_report");
        assertThat(projects.calls()).containsExactly("keys", "info Component_city", "aggregation ids=p1,p2,p3 date=1782777600000 type=PEREFORMAT");
        assertThat(chat.sendStatus("ещё")).isEqualTo(410);
    }

    @Test
    void withoutConditionsTheSummaryIsAskedForAllProjects() throws Exception {
        modelUnderstandsParams("2026-06-30", "KASSOVO-INKASSATORSKIE");
        Chat chat = startChat("Отчёт по проектам на 30 июня по кассово-инкассаторским центрам");
        assertThat(chat.stage()).isEqualTo("AWAITING_CONFIRMATION");

        confirm(chat);

        assertThat(chat.reply()).startsWith("## Отчёт по проектам на 30.06.2026\n\nТип: Кассово-инкассаторские центры\n\n| ТБ / ГОСБ |");
        assertThat(chat.last.at("/result/finished").asBoolean()).isTrue();
        assertThat(chat.last.at("/result/payload").isMissingNode()).isTrue();
        assertThat(projects.calls()).containsExactly("keys", "aggregation ids=* date=1782777600000 type=KASSOVO-INKASSATORSKIE");
    }

    @Test
    void newDateReplacesOnlyTheDateAndTheConditionsAndTypeStay() throws Exception {
        Chat chat = startWithSamaraAndKazanOnJune30();
        modelUnderstandsParams("2026-07-01", "none");

        chat.say("нет, на 1 июля");

        assertThat(chat.reply()).isEqualTo("Понял условия так (подойдёт проект, у которого совпадёт хотя бы одно значение):\n— Город = Самара\n— Город = Казань\n"
                + "Дата отчёта: 01.07.2026.\nТип отчёта: Объекты переформатирования.\n" + CONFIRM);
        assertThat(chat.stage()).isEqualTo("AWAITING_CONFIRMATION");

        confirm(chat);

        assertThat(projects.calls()).contains("aggregation ids=p1,p2,p3 date=1782864000000 type=PEREFORMAT");
    }

    @Test
    void correctionOfOneConditionKeepsTheOthersAndTheDateAndTheType() throws Exception {
        Chat chat = startWithSamaraAndKazanOnJune30();
        modelUnderstandsParams("", "none");
        llm.on("edit_conditions", Map.of("change", List.of(Map.of("term", "T2", "value", "Тольятти"))));

        chat.say("не Казань, а Тольятти");

        assertThat(chat.reply()).contains("— Город = Самара\n", "— Город = Тольятти\n", "Дата отчёта: 30.06.2026.", "Тип отчёта: Объекты переформатирования.").doesNotContain("Казань");
        assertThat(llm.calls().stream().filter(c -> c.getFunction().getName().equals("edit_conditions")).reduce((a, b) -> b).orElseThrow().getSystemPrompt())
                .contains("T1: Город = Самара\nT2: Город = Казань");
    }

    @Test
    void messageThatChangesNothingKeepsEverythingAndAsksAgain() throws Exception {
        Chat chat = startWithSamaraAndKazanOnJune30();
        modelUnderstandsParams("", "none");

        chat.say("ну не знаю");

        assertThat(chat.reply()).startsWith("Новых значений не нашёл. Условия прежние: Город = Самара; Город = Казань. Дата отчёта: 30.06.2026. Тип отчёта: Объекты переформатирования.")
                .endsWith(CONFIRM);
        assertThat(chat.stage()).isEqualTo("AWAITING_CONFIRMATION");
    }

    @Test
    void declineAsksWhatToFixAndTheStageIsActiveAgain() throws Exception {
        Chat chat = startWithSamaraAndKazanOnJune30();
        llm.on("detect_intent", Map.of("intent", "decline"));

        chat.say("нет");

        assertThat(chat.reply()).isEqualTo("Хорошо. Напишите, что поправить: условия, дату отчёта или тип.");
        assertThat(chat.stage()).isEqualTo("ACTIVE");
        assertThat(chat.last.at("/result/finished").asBoolean()).isFalse();
    }

    @Test
    void valueWithoutAKeyIsAskedAboutAndConfirmationComesOnlyAfterTheKeyIsKnown() throws Exception {
        modelUnderstandsConditions(term("54", "unclear"));
        modelUnderstandsParams("2026-06-30", "PEREFORMAT");
        Chat chat = startChat("Отчёт по проектам на 30 июня, переформатирование: 54");
        assertThat(chat.reply()).contains("«54» (ключ не определён)").contains("Напишите, например: «54 — это ТБ».").doesNotContain("Строить отчёт");
        assertThat(chat.stage()).isEqualTo("ACTIVE");

        modelUnderstandsParams("", "none");
        llm.on("edit_conditions", Map.of("change", List.of(Map.of("term", "T1", "key", "K1"))));
        chat.say("54 — это ТБ");

        assertThat(chat.reply()).contains("Понял условие так: ТБ = Поволжский банк.").doesNotContain("угадал").endsWith(CONFIRM);
        assertThat(chat.stage()).isEqualTo("AWAITING_CONFIRMATION");
    }

    @Test
    void whenNoProjectMatchesTheTaskStaysOpenAndOtherWordingCanBeTried() throws Exception {
        modelUnderstandsConditions(term("Питер", "K2"));
        modelUnderstandsParams("2026-06-30", "PEREFORMAT");
        Chat chat = startChat("Отчёт по проектам на 30 июня, переформатирование, город Питер");

        confirm(chat);

        assertThat(chat.last.get("status").asText()).isEqualTo("DONE");
        assertThat(chat.reply()).startsWith("По этим условиям проектов не нашлось.").contains("Город = Питер");
        assertThat(chat.last.at("/result/finished").asBoolean()).isFalse();
        assertThat(chat.stage()).isEqualTo("ACTIVE");
        assertThat(chat.stepNames()).containsExactly("detect_intent", "select_projects", "build_report");
        assertThat(chat.last.get("steps").get(2).get("status").asText()).isEqualTo("SKIPPED");
        assertThat(summaryCalls()).isZero();

        llm.on("detect_intent", Map.of("intent", "dialog"));
        modelUnderstandsParams("", "none");
        llm.on("edit_conditions", Map.of("change", List.of(Map.of("term", "T1", "value", "Санкт-Петербург"))));
        chat.say("Питер — это Санкт-Петербург");
        assertThat(chat.stage()).isEqualTo("AWAITING_CONFIRMATION");
        confirm(chat);

        assertThat(chat.reply()).startsWith("## Отчёт по проектам на 30.06.2026");
        assertThat(chat.last.at("/result/finished").asBoolean()).isTrue();
        assertThat(projects.calls()).contains("aggregation ids=p4,p5 date=1782777600000 type=PEREFORMAT");
    }

    @Test
    void fuzzyWordingIsMatchedAgainstTheValuesProjectsHaveAndShownInTheReport() throws Exception {
        modelUnderstandsConditions(term("Питер", "K2"), term("Атлантида", "K2"));
        modelUnderstandsParams("2026-06-30", "PROCHIE");
        Chat chat = startChat("Отчёт по проектам на 30 июня, прочие, город Питер и Атлантида");
        llm.on("match_key_values", call -> call.getUserText().contains("Питер") ? Map.of("values", List.of("V3")) : Map.of("values", List.of()));

        confirm(chat);

        assertThat(chat.reply()).contains("Тип: Прочие объекты", "Значения сопоставлены по смыслу: «Город = Питер» → Санкт-Петербург.", "Не нашёл у проектов значений: Город = Атлантида.");
        assertThat(projects.calls()).contains("aggregation ids=p4,p5 date=1782777600000 type=PROCHIE");
    }

    @Test
    void emptySummaryKeepsTheTaskOpenSoTheTypeCanBeChanged() throws Exception {
        projects.setAggregation(List.of());
        Chat chat = startWithSamaraAndKazanOnJune30();

        confirm(chat);

        assertThat(chat.reply()).isEqualTo("По этим параметрам проектов группы «Исполнение» не нашлось. Поправьте условия, дату отчёта или тип.");
        assertThat(chat.stage()).isEqualTo("ACTIVE");
        assertThat(chat.last.at("/result/finished").asBoolean()).isFalse();

        projects.reset();
        llm.on("detect_intent", Map.of("intent", "dialog"));
        modelUnderstandsParams("", "RENOVACIY");
        chat.say("а по реновации?");
        assertThat(chat.reply()).contains("Тип отчёта: Объекты реновации.");
        confirm(chat);

        assertThat(chat.reply()).contains("Тип: Объекты реновации");
        assertThat(chat.last.at("/result/finished").asBoolean()).isTrue();
    }

    @Test
    void projectServiceOutageFailsTheMessageAndTheSessionIsReleased() throws Exception {
        modelUnderstandsConditions(term("Самара", "K2"));
        projects.failNext(100);

        Chat chat = startChat("Отчёт по проектам, город Самара");

        assertThat(chat.last.get("status").asText()).isEqualTo("FAILED");
        assertThat(chat.last.at("/error/code").asText()).isEqualTo("STEP_FAILED");
        assertThat(chat.last.at("/error/message").asText()).doesNotContain("project-service");
        assertThat(chat.sessionRow().get("busy").asBoolean()).isFalse();

        projects.failNext(0);
        modelUnderstandsParams("2026-06-30", "PEREFORMAT");
        chat.say("город Самара, на 30 июня, переформатирование");
        assertThat(chat.last.get("status").asText()).isEqualTo("DONE");
        assertThat(chat.stage()).isEqualTo("AWAITING_CONFIRMATION");
    }
}
