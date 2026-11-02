package ru.sbrf.cpri.agent.task.projectreport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static ru.sbrf.cpri.agent.support.FakeProjects.CITY;
import static ru.sbrf.cpri.agent.support.FakeProjects.STREET;
import static ru.sbrf.cpri.agent.support.ProjectReportFixtures.REPORT_DATE;
import static ru.sbrf.cpri.agent.support.ProjectReportFixtures.ctx;
import static ru.sbrf.cpri.agent.support.ProjectReportFixtures.view;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.client.dto.AggregationTbDto;
import ru.sbrf.cpri.agent.exceptions.StepFailedException;
import ru.sbrf.cpri.agent.support.FakeLlm;
import ru.sbrf.cpri.agent.support.FakeProjects;
import ru.sbrf.cpri.agent.task.projectreport.llm.ConditionsParser;
import ru.sbrf.cpri.agent.task.projectreport.llm.KeyValueMatcher;
import ru.sbrf.cpri.agent.task.projectreport.llm.ReportParamsParser;
import ru.sbrf.cpri.agent.task.projectreport.model.Conditions;
import ru.sbrf.cpri.agent.task.projectreport.model.ConditionsChange;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportParams;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportType;
import ru.sbrf.cpri.agent.task.projectreport.model.Term;
import ru.sbrf.cpri.agent.task.projectreport.steps.BuildReportStep;
import ru.sbrf.cpri.agent.task.projectreport.steps.MapConditionsStep;
import ru.sbrf.cpri.agent.task.projectreport.steps.MapReportParamsStep;
import ru.sbrf.cpri.agent.task.projectreport.steps.ReportReplyStep;
import ru.sbrf.cpri.agent.task.projectreport.steps.SelectProjectsStep;
import ru.sbrf.cpri.agent.task.spi.NegativeStepOutcome;
import ru.sbrf.cpri.agent.task.spi.OkStepOutcome;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;
import ru.sbrf.cpri.agent.task.spi.StepResultEntry;
import ru.sbrf.cpri.agent.task.spi.StepResults;

/** Функции шагов «Отчёта по проектам»: что возвращает каждый шаг и что записывает в состояние. */
class ProjectReportStepsTest {

    private final FakeLlm llm = new FakeLlm();
    private final FakeProjects projects = new FakeProjects();
    private final ProjectReportTexts texts = new ProjectReportTexts();

    private final MapConditionsStep mapConditions = new MapConditionsStep(projects, new ConditionsParser(llm));
    private final MapReportParamsStep mapReportParams = new MapReportParamsStep(new ReportParamsParser(llm, Clock.fixed(Instant.parse("2026-11-01T09:00:00Z"), ZoneOffset.UTC)));
    private final ReportReplyStep reportReply = new ReportReplyStep(texts);
    private final SelectProjectsStep selectProjects = new SelectProjectsStep(projects, new KeyValueMatcher(llm));
    private final BuildReportStep buildReport = new BuildReportStep(projects);

    private static final Term SAMARA = new Term(CITY, "Город", "Самара", false);
    private static final Term LENINA = new Term(STREET, "Улица", "Ленина", true);
    private static final Term KAZAN = new Term(CITY, "Город", "Казань", false);
    private static final Conditions SAMARA_LENINA_KAZAN = new Conditions(List.of(SAMARA, LENINA, KAZAN));
    private static final ReportParams PEREFORMAT_ON_JUNE_30 = new ReportParams(REPORT_DATE, ReportType.PEREFORMAT);

    private static Map<String, Object> term(String value, String key) {
        return Map.of("value", value, "key", key);
    }

    // ------------------------------------------------------------------ map_conditions

    @Test
    void mapConditionsSavesUnderstoodConditionsAndReportsThatTheyChanged() {
        llm.on("parse_conditions", Map.of("terms", List.of(term("Самара", "K2"), term("Казань", "K2"))));

        OkStepOutcome ok = (OkStepOutcome) mapConditions.execute(ctx("город Самара или город Казань", Conditions.empty()));

        assertThat(ConditionsChange.of(ok.getData())).isEqualTo(ConditionsChange.CHANGED);
        assertThat(ok.getData()).doesNotContainKey("reply");
        assertThat(Conditions.fromState(ok.getStatePatch().get("conditions"))).isEqualTo(new Conditions(List.of(SAMARA, KAZAN)));
        assertThat(projects.calls()).containsExactly("keys");
    }

    @Test
    void mapConditionsTellsTheParserWhichReportParamsAreAlreadyTakenFromTheMessage() {
        llm.on("parse_conditions", Map.of("terms", List.of()));

        mapConditions.execute(ctx("Самара, переформатирование", Conditions.empty(), PEREFORMAT_ON_JUNE_30));

        assertThat(llm.calls().get(0).getSystemPrompt()).contains("Тип отчёта уже взят из сообщения отдельно: Объекты переформатирования")
                .contains("Дата отчёта уже взята из сообщения отдельно: 30.06.2026");
    }

    @Test
    void correctionChangesOnlyWhatItIsAboutAndKeepsTheRestInTheState() {
        Conditions previous = new Conditions(List.of(SAMARA, LENINA));
        llm.on("edit_conditions", Map.of("change", List.of(Map.of("term", "T1", "value", "Казань"))));

        OkStepOutcome ok = (OkStepOutcome) mapConditions.execute(ctx("лучше Казань", previous));

        assertThat(llm.calls().get(0).getFunction().getName()).isEqualTo("edit_conditions");
        assertThat(llm.calls().get(0).getSystemPrompt()).contains("T1: Город = Самара\nT2: Улица = Ленина");
        assertThat(Conditions.fromState(ok.getStatePatch().get("conditions")).getTerms()).containsExactly(new Term(CITY, "Город", "Казань", false), LENINA);
        assertThat(ConditionsChange.of(ok.getData())).isEqualTo(ConditionsChange.CHANGED);
    }

    @Test
    void removingEveryConditionClearsTheState() {
        llm.on("edit_conditions", Map.of("remove", List.of("T1")));

        OkStepOutcome ok = (OkStepOutcome) mapConditions.execute(ctx("убери всё", new Conditions(List.of(SAMARA))));

        assertThat(ConditionsChange.of(ok.getData())).isEqualTo(ConditionsChange.CLEARED);
        assertThat(ok.getStatePatch()).containsOnlyKeys("conditions").containsEntry("conditions", null);
    }

    @Test
    void messageWithoutConditionsLeavesTheStateAsItWas() {
        llm.on("parse_conditions", Map.of("terms", List.of()));

        OkStepOutcome first = (OkStepOutcome) mapConditions.execute(ctx("привет", Conditions.empty()));
        OkStepOutcome again = (OkStepOutcome) mapConditions.execute(ctx("спасибо", new Conditions(List.of(SAMARA))));

        assertThat(ConditionsChange.of(first.getData())).isEqualTo(ConditionsChange.UNCHANGED);
        assertThat(first.getStatePatch()).isEmpty();
        assertThat(ConditionsChange.of(again.getData())).isEqualTo(ConditionsChange.UNCHANGED);
        assertThat(again.getStatePatch()).isEmpty();
    }

    @Test
    void mapConditionsReportsWhenProjectServiceHasNoKeysAndDoesNotAskTheModel() {
        projects.setKeys(List.of());

        OkStepOutcome ok = (OkStepOutcome) mapConditions.execute(ctx("Самара", Conditions.empty()));

        assertThat(ConditionsChange.of(ok.getData())).isEqualTo(ConditionsChange.NO_KEYS);
        assertThat(llm.calls()).isEmpty();
    }

    @Test
    void projectServiceFailureIsATechnicalFailureSoTheStepIsRetried() {
        projects.failNext(1);

        assertThatThrownBy(() -> mapConditions.execute(ctx("Самара", Conditions.empty()))).isInstanceOf(StepFailedException.class);
    }

    // ------------------------------------------------------------------ map_report_params

    @Test
    void mapReportParamsSavesTheNamedDateAndType() {
        llm.on("parse_report_params", Map.of("report_date", "2026-06-30", "report_type", "KASSOVO-INKASSATORSKIE"));

        OkStepOutcome ok = (OkStepOutcome) mapReportParams.execute(ctx("на конец июня, ККЦ", Conditions.empty()));

        assertThat(ok.getStatePatch()).containsOnly(Map.entry("reportDate", "2026-06-30"), Map.entry("reportType", "KASSOVO-INKASSATORSKIE"));
        assertThat(ok.getData()).containsEntry("dateChanged", true).containsEntry("typeChanged", true);
    }

    @Test
    void mapReportParamsKeepsWhatIsAlreadyKnownAndWritesNothingForTheSameValues() {
        llm.on("parse_report_params", Map.of("report_date", "2026-06-30", "report_type", "PEREFORMAT"));

        OkStepOutcome same = (OkStepOutcome) mapReportParams.execute(ctx("да, на 30 июня", Conditions.empty(), PEREFORMAT_ON_JUNE_30));

        assertThat(same.getStatePatch()).isEmpty();
        assertThat(same.getData()).isEmpty();
    }

    @Test
    void newDateReplacesTheOldOneAndLeavesTheTypeAlone() {
        llm.on("parse_report_params", Map.of("report_date", "2026-07-01", "report_type", "none"));

        OkStepOutcome ok = (OkStepOutcome) mapReportParams.execute(ctx("нет, на 1 июля", Conditions.empty(), PEREFORMAT_ON_JUNE_30));

        assertThat(ok.getStatePatch()).containsOnly(Map.entry("reportDate", "2026-07-01"));
        assertThat(ok.getData()).containsEntry("dateChanged", true).doesNotContainKey("typeChanged");
    }

    @Test
    void mapReportParamsPassesOnWhatItDidNotUnderstand() {
        llm.on("parse_report_params", Map.of("report_date", "вчера", "report_type", "MYSTERY"));

        OkStepOutcome ok = (OkStepOutcome) mapReportParams.execute(ctx("вчера, мистерия", Conditions.empty(), PEREFORMAT_ON_JUNE_30));

        assertThat(ok.getStatePatch()).isEmpty();
        assertThat(ok.getData()).containsEntry("unclearDate", "вчера").containsEntry("unclearType", "MYSTERY");
    }

    // ------------------------------------------------------------------ report_reply

    private static StepResults results(ConditionsChange change, Map<String, Object> params) {
        return new StepResults(List.of(
                new StepResultEntry(ProjectReportSteps.MAP_CONDITIONS, -1, StepOutcome.ok(Map.of(ConditionsChange.DATA_KEY, change.name()))),
                new StepResultEntry(ProjectReportSteps.MAP_REPORT_PARAMS, -1, StepOutcome.ok(params))));
    }

    private String reply(Conditions conditions, ReportParams params, ConditionsChange change, Map<String, Object> named) {
        return ((OkStepOutcome) reportReply.execute(ctx("x", view(conditions, params), results(change, named)))).getData().get("reply").toString();
    }

    @Test
    void firstMessageWithNothingKnownJustAsksForTheDateAndTheType() {
        assertThat(reply(Conditions.empty(), ReportParams.empty(), ConditionsChange.UNCHANGED, Map.of()))
                .isEqualTo(texts.askForParams(true, true, true, null, null))
                .startsWith("Назовите дату отчёта и тип отчёта: Объекты переформатирования, Кассово-инкассаторские центры, Объекты реновации или Прочие объекты.")
                .endsWith("Можно добавить значения ключей проектов, например: «город Самара, ТБ Поволжский банк».");
    }

    @Test
    void everythingKnownIsListedAndNothingIsAskedFor() {
        assertThat(reply(new Conditions(List.of(SAMARA, KAZAN)), PEREFORMAT_ON_JUNE_30, ConditionsChange.CHANGED, Map.of("dateChanged", true, "typeChanged", true)))
                .isEqualTo(texts.understood(new Conditions(List.of(SAMARA, KAZAN))) + "\nДата отчёта: 30.06.2026.\nТип отчёта: Объекты переформатирования.");
    }

    @Test
    void withoutConditionsTheUserIsToldTheReportCoversAllProjects() {
        assertThat(reply(Conditions.empty(), PEREFORMAT_ON_JUNE_30, ConditionsChange.UNCHANGED, Map.of("dateChanged", true, "typeChanged", true)))
                .isEqualTo("Дата отчёта: 30.06.2026.\nТип отчёта: Объекты переформатирования.\nУсловий по ключам нет, отчёт будет по всем проектам.");
    }

    @Test
    void whenOnlyTheDateWasNamedTheReplyAcknowledgesItAndAsksForTheTypeWithoutSayingNothingWasFound() {
        String reply = reply(Conditions.empty(), new ReportParams(REPORT_DATE, null), ConditionsChange.UNCHANGED, Map.of("dateChanged", true));

        assertThat(reply).isEqualTo("Дата отчёта: 30.06.2026.\nНазовите тип отчёта: Объекты переформатирования, Кассово-инкассаторские центры, Объекты реновации или Прочие объекты.")
                .doesNotContain("Новых значений");
    }

    @Test
    void messageThatChangedNothingSaysSoAndRepeatsWhatIsKnown() {
        assertThat(reply(new Conditions(List.of(SAMARA)), PEREFORMAT_ON_JUNE_30, ConditionsChange.UNCHANGED, Map.of()))
                .isEqualTo("Новых значений не нашёл. Условия прежние: Город = Самара. Дата отчёта: 30.06.2026. Тип отчёта: Объекты переформатирования.");
        assertThat(reply(Conditions.empty(), new ReportParams(REPORT_DATE, null), ConditionsChange.UNCHANGED, Map.of()))
                .startsWith("Новых значений не нашёл. Дата отчёта: 30.06.2026.\nНазовите тип отчёта:");
    }

    @Test
    void whatWasNotUnderstoodIsSaidBeforeTheRequest() {
        assertThat(reply(Conditions.empty(), new ReportParams(null, ReportType.PROCHIE), ConditionsChange.UNCHANGED, Map.of("unclearDate", "вчера")))
                .isEqualTo("Тип отчёта: Прочие объекты.\nНе понял дату «вчера». Назовите дату отчёта, например: «на 30 июня».");
    }

    @Test
    void clearedConditionsAndMissingKeysAreMentionedFirst() {
        assertThat(reply(Conditions.empty(), PEREFORMAT_ON_JUNE_30, ConditionsChange.CLEARED, Map.of()))
                .startsWith(texts.allRemoved() + "\nДата отчёта: 30.06.2026.").endsWith(texts.noConditionsNote());
        assertThat(reply(Conditions.empty(), ReportParams.empty(), ConditionsChange.NO_KEYS, Map.of())).startsWith(texts.noKeys() + "\n");
    }

    @Test
    void unresolvedKeyIsExplainedByTheConditionsText() {
        Conditions lost = new Conditions(List.of(new Term(null, null, "54", false)));

        assertThat(reply(lost, PEREFORMAT_ON_JUNE_30, ConditionsChange.CHANGED, Map.of())).contains("«54» (ключ не определён)").contains("Не понял, к какому ключу относится: «54»");
    }

    // ------------------------------------------------------------------ select_projects

    @Test
    void selectProjectsTakesProjectsMatchingAnyConditionWithoutAskingTheModelForExactValues() {
        OkStepOutcome ok = (OkStepOutcome) selectProjects.execute(ctx("да", SAMARA_LENINA_KAZAN));

        assertThat(ok.getData().get("projectIds")).isEqualTo(List.of("p1", "p2", "p3"));
        assertThat(ok.getData().get("matched")).as("точные совпадения не объясняются").isEqualTo(List.of());
        assertThat(ok.getData().get("unmatched")).isEqualTo(List.of());
        assertThat(projects.calls()).containsExactly("info " + CITY + "," + STREET);
        assertThat(llm.calls()).isEmpty();
    }

    @Test
    void selectProjectsMatchesOtherWordingAmongTheValuesProjectsReallyHave() {
        llm.on("match_key_values", Map.of("values", List.of("V3")));
        Conditions piter = new Conditions(List.of(new Term(CITY, "Город", "Питер", false)));

        OkStepOutcome ok = (OkStepOutcome) selectProjects.execute(ctx("да", piter));

        assertThat(ok.getData().get("projectIds")).isEqualTo(List.of("p4", "p5"));
        assertThat(ok.getData().get("matched")).isEqualTo(List.of(Map.of("term", "Город = Питер", "values", List.of("Санкт-Петербург"))));
        assertThat(llm.calls().get(0).getSystemPrompt()).contains("V1: Самара").contains("V2: Казань").contains("V3: Санкт-Петербург");
    }

    @Test
    void conditionNobodyHasValuesForIsReportedWhileTheOthersStillWork() {
        Conditions conditions = new Conditions(List.of(SAMARA, new Term(CITY, "Город", "Атлантида", false)));

        OkStepOutcome ok = (OkStepOutcome) selectProjects.execute(ctx("да", conditions));

        assertThat(ok.getData().get("projectIds")).isEqualTo(List.of("p1", "p2"));
        assertThat(ok.getData().get("unmatched")).isEqualTo(List.of("Город = Атлантида"));
    }

    @Test
    void selectProjectsIsNegativeAndNamesTheValuesNobodyHas() {
        Conditions conditions = new Conditions(List.of(new Term(CITY, "Город", "Питер", false)));

        NegativeStepOutcome negative = (NegativeStepOutcome) selectProjects.execute(ctx("да", conditions));

        assertThat(negative.getKind()).isEqualTo(ProjectReportSteps.PROJECTS_NOT_FOUND);
        assertThat(negative.getPayload().get("missing")).isEqualTo(List.of("Город = Питер"));
    }

    @Test
    void withoutConditionsNoProjectsAreSelectedAndProjectServiceIsNotAsked() {
        OkStepOutcome ok = (OkStepOutcome) selectProjects.execute(ctx("да", Conditions.empty()));

        assertThat(ok.getData()).doesNotContainKey("projectIds");
        assertThat(projects.calls()).isEmpty();
        assertThat(llm.calls()).isEmpty();
    }

    @Test
    void conditionsWithoutAnyKeyFindNothing() {
        StepOutcome out = selectProjects.execute(ctx("да", new Conditions(List.of(new Term(null, null, "54", false)))));

        assertThat(((NegativeStepOutcome) out).getKind()).isEqualTo(ProjectReportSteps.PROJECTS_NOT_FOUND);
        assertThat(projects.calls()).isEmpty();
    }

    // ------------------------------------------------------------------ build_report

    private static StepResults selected(Map<String, Object> data) {
        return new StepResults(List.of(new StepResultEntry(ProjectReportSteps.SELECT_PROJECTS, -1, StepOutcome.ok(data))));
    }

    private static StepResults selected(List<String> ids) {
        return selected(Map.of("projectIds", ids, "matched", List.of(), "unmatched", List.of()));
    }

    @Test
    void buildReportAsksForTheSummaryOfTheSelectedProjectsOnTheDateAndAnswersWithTheTable() {
        OkStepOutcome ok = (OkStepOutcome) buildReport.execute(ctx("да", view(SAMARA_LENINA_KAZAN, PEREFORMAT_ON_JUNE_30), selected(List.of("p1", "p3"))));

        assertThat(ok.getData().get("reply").toString()).startsWith("## Отчёт по проектам на 30.06.2026\n\nТип: Объекты переформатирования\n")
                .contains("Условия: Город = Самара; Улица = Ленина; Город = Казань").contains("| **ТБ 54 Поволжский банк** | 4 / 3 | {ok:1} / {bad:1} · 67% |")
                .contains("| ГОСБ 8592 Самарское |").contains("| **Итого** | 6 / 5 |");
        assertThat(projects.calls()).containsExactly("aggregation ids=p1,p3 date=1782777600000 type=PEREFORMAT");
    }

    @Test
    void buildReportReturnsTheIdsOfTheFilteredProjectsInThePayloadSoTheClientCanListThem() {
        OkStepOutcome ok = (OkStepOutcome) buildReport.execute(ctx("да", view(SAMARA_LENINA_KAZAN, PEREFORMAT_ON_JUNE_30), selected(List.of("p1", "p3"))));

        assertThat(ok.getData().get("payload")).isEqualTo(Map.of("projectIds", List.of("p1", "p3")));
    }

    @Test
    void withoutAFilterThePayloadHasNoProjectIdsBecauseTheReportCoversAllProjects() {
        OkStepOutcome ok = (OkStepOutcome) buildReport.execute(ctx("да", view(Conditions.empty(), PEREFORMAT_ON_JUNE_30), selected(Map.of("matched", List.of(), "unmatched", List.of()))));

        assertThat(ok.getData()).doesNotContainKey("payload");
    }

    @Test
    void withoutSelectedIdsTheWholeReportIsRequested() {
        buildReport.execute(ctx("да", view(Conditions.empty(), new ReportParams(REPORT_DATE, ReportType.KASSOVO_INKASSATORSKIE)), selected(Map.of("matched", List.of(), "unmatched", List.of()))));

        assertThat(projects.calls()).containsExactly("aggregation ids=* date=1782777600000 type=KASSOVO-INKASSATORSKIE");
    }

    @Test
    void buildReportShowsWhatWasMatchedBySenseAndWhatNobodyHas() {
        OkStepOutcome ok = (OkStepOutcome) buildReport.execute(ctx("да", view(SAMARA_LENINA_KAZAN, PEREFORMAT_ON_JUNE_30), selected(Map.of("projectIds", List.of("p4", "p5"),
                "matched", List.of(Map.of("term", "Город = Питер", "values", List.of("Санкт-Петербург"))), "unmatched", List.of("Город = Атлантида")))));

        assertThat(ok.getData().get("reply").toString()).contains("Значения сопоставлены по смыслу: «Город = Питер» → Санкт-Петербург.")
                .contains("Не нашёл у проектов значений: Город = Атлантида.");
    }

    @Test
    void emptySummaryIsNegativeSoTheStageStaysOpen() {
        projects.setAggregation(List.of());
        NegativeStepOutcome none = (NegativeStepOutcome) buildReport.execute(ctx("да", view(SAMARA_LENINA_KAZAN, PEREFORMAT_ON_JUNE_30), selected(List.of("p1"))));
        projects.setAggregation(List.of(new AggregationTbDto("54", "Банк", 0, 0, null, null, null, null), new AggregationTbDto("13", "Банк", null, null, null, null, null, null)));
        NegativeStepOutcome zeros = (NegativeStepOutcome) buildReport.execute(ctx("да", view(SAMARA_LENINA_KAZAN, PEREFORMAT_ON_JUNE_30), selected(List.of("p1"))));

        assertThat(none.getKind()).isEqualTo(ProjectReportSteps.REPORT_EMPTY);
        assertThat(zeros.getKind()).isEqualTo(ProjectReportSteps.REPORT_EMPTY);
    }

    @Test
    void aggregationFailureIsATechnicalFailureSoTheStepIsRetried() {
        projects.failNext(1);

        assertThatThrownBy(() -> buildReport.execute(ctx("да", view(Conditions.empty(), PEREFORMAT_ON_JUNE_30), selected(List.of()))))
                .isInstanceOf(StepFailedException.class);
    }
}
