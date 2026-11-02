package ru.sbrf.cpri.agent.task.projectreport.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static ru.sbrf.cpri.agent.support.FakeProjects.CITY;
import static ru.sbrf.cpri.agent.support.FakeProjects.STREET;
import static ru.sbrf.cpri.agent.support.FakeProjects.ZTB;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.client.dto.ProjectKeyDto;
import ru.sbrf.cpri.agent.support.FakeLlm;
import ru.sbrf.cpri.agent.support.FakeProjects;
import ru.sbrf.cpri.agent.task.projectreport.model.Conditions;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportParams;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportType;
import ru.sbrf.cpri.agent.task.projectreport.model.Term;

/** Поправка условий: модель возвращает только изменения, всё, что она не назвала, остаётся как было. */
@SuppressWarnings("unchecked")
class ConditionsCorrectionTest {

    private final FakeLlm llm = new FakeLlm();
    private final ConditionsParser parser = new ConditionsParser(llm);
    private final List<ProjectKeyDto> keys = FakeProjects.defaultKeys();

    private static final Term SAMARA = new Term(CITY, "Город", "Самара", false);
    private static final Term LENINA = new Term(STREET, "Улица", "Ленина", true);
    private static final Term KAZAN = new Term(CITY, "Город", "Казань", true);

    /** T1 Самара, T2 Ленина, T3 Казань. */
    private final Conditions previous = new Conditions(List.of(SAMARA, LENINA, KAZAN));

    private Conditions parse(String text, List<ProjectKeyDto> keys, Conditions current) {
        return parser.parse(text, keys, current, ReportParams.empty());
    }

    private static Map<String, Object> term(String value, String key) {
        return Map.of("value", value, "key", key);
    }

    private Conditions correct(String message, Map<String, Object> ops) {
        llm.on("edit_conditions", ops);
        return parse(message, keys, previous);
    }

    @Test
    void firstMessageIsParsedAndCorrectionsGoThroughTheEditFunction() {
        llm.on("parse_conditions", Map.of("terms", List.of(term("Самара", "K2"))));
        parse("Самара", keys, Conditions.empty());
        correct("ничего", Map.of());

        assertThat(llm.count("parse_conditions")).isEqualTo(1);
        assertThat(llm.count("edit_conditions")).isEqualTo(1);
    }

    @Test
    void noChangesFromTheModelMeansTheConditionsStayExactlyAsTheyWere() {
        assertThat(correct("спасибо", Map.of())).isEqualTo(previous);
    }

    @Test
    void promptShowsTheCurrentConditionsAsNumberedTerms() {
        correct("x", Map.of());

        String prompt = llm.calls().get(0).getSystemPrompt();
        assertThat(prompt).contains("T1: Город = Самара\nT2: Улица = Ленина\nT3: Город = Казань").doesNotContain("Группа")
                .contains("Верни ТОЛЬКО изменения").contains("убери все текущие условия и добавь новые").contains("K1: ТБ (значения: Поволжский банк;");
        assertThat(llm.calls().get(0).getUserText()).isEqualTo("x");
    }

    @Test
    void messageAboutOnlyTheDateOrTheTypeMustLeaveTheConditionsAlone() {
        correct("нет, на 1 июля", Map.of());

        assertThat(llm.calls().get(0).getSystemPrompt()).contains("поправляет только дату или тип отчёта («нет, на 1 июля»")
                .contains("условий не касается: не убирай и не меняй условия").contains("Слово «нет» в начале само по себе ничего не убирает");
    }

    @Test
    void correctionPromptAlsoNamesTheReportTypeSoItsWordsAreNotAddedAsConditions() {
        llm.on("edit_conditions", Map.of());

        parser.parse("а по реновации?", keys, previous, new ReportParams(null, ReportType.RENOVACIY));

        assertThat(llm.calls().get(0).getSystemPrompt()).contains("Тип отчёта уже взят из сообщения отдельно: Объекты реновации (реновация, обновление)")
                .doesNotContain("Дата отчёта уже взята");
    }

    @Test
    void schemaHasNoRequiredFieldsSoOmittingEverythingIsTheSafeAnswer() {
        correct("x", Map.of());

        Map<String, Object> schema = llm.calls().get(0).getFunction().getParameters();
        Map<String, Object> properties = (Map<String, Object>) schema.get("properties");
        assertThat((List<String>) schema.get("required")).isEmpty();
        assertThat(properties).containsOnlyKeys("remove", "change", "add");
        assertThat((List<String>) ((Map<String, Object>) ((Map<String, Object>) properties.get("remove")).get("items")).get("enum")).containsExactly("T1", "T2", "T3");
        Map<String, Object> change = (Map<String, Object>) ((Map<String, Object>) properties.get("change")).get("items");
        assertThat((List<String>) change.get("required")).containsExactly("term");
    }

    @Test
    void namingTheKeyOfOneValueTouchesOnlyThatTermAndTheOthersStay() {
        Conditions twoOfOneKind = new Conditions(List.of(new Term(CITY, "Город", "дерево", true), new Term(CITY, "Город", "54", true)));
        llm.on("edit_conditions", Map.of("change", List.of(Map.of("term", "T2", "key", "K1"))));

        Conditions result = parse("54 — это ТБ", keys, twoOfOneKind);

        assertThat(result.getTerms()).containsExactly(new Term(CITY, "Город", "дерево", true), new Term(ZTB, "ТБ", "Поволжский банк", false));
    }

    @Test
    void newValueReplacesOnlyTheNamedTerm() {
        Conditions result = correct("вместо Казани — Пенза", Map.of("change", List.of(Map.of("term", "T3", "value", "Пенза"))));

        assertThat(result.getTerms()).containsExactly(SAMARA, LENINA, new Term(CITY, "Город", "Пенза", true));
    }

    @Test
    void valueChangeKeepsTheMarkOfAKeyTheUserNamedEarlier() {
        Conditions result = correct("лучше Тольятти", Map.of("change", List.of(Map.of("term", "T1", "value", "Тольятти"))));

        assertThat(result.getTerms().get(0)).isEqualTo(new Term(CITY, "Город", "Тольятти", false));
    }

    @Test
    void keyNameInTheNewValueIsCutAndAKeyNamedNowIsNotGuessed() {
        Conditions result = correct("это улица Садовая", Map.of("change", List.of(Map.of("term", "T3", "value", "улица Садовая", "key", "K3"))));

        assertThat(result.getTerms().get(2)).isEqualTo(new Term(STREET, "Улица", "Садовая", false));
    }

    @Test
    void removedTermsGoAndTheRestStays() {
        Conditions result = correct("без улицы и без Казани", Map.of("remove", List.of("T2", "T3")));

        assertThat(result.getTerms()).containsExactly(SAMARA);
    }

    @Test
    void addedConditionsComeAfterTheCurrentOnes() {
        Conditions result = correct("и ещё ТБ Поволжский банк и Воронеж", Map.of("add", List.of(term("Поволжский банк", "K1"), term("Воронеж", "K2"))));

        assertThat(result.getTerms()).containsExactly(SAMARA, LENINA, KAZAN, new Term(ZTB, "ТБ", "Поволжский банк", false), new Term(CITY, "Город", "Воронеж", true));
    }

    @Test
    void addedValueOfAKeyThatIsAlreadyThereIsJustOneMoreCondition() {
        Conditions result = correct("и ещё улица Садовая", Map.of("add", List.of(term("Садовая", "K3"))));

        assertThat(result.getTerms()).containsExactly(SAMARA, LENINA, KAZAN, new Term(STREET, "Улица", "Садовая", false));
    }

    @Test
    void startingOverIsRemovingEverythingAndAddingTheNewOnes() {
        Conditions fresh = correct("нет, нужна только Пенза", Map.of("remove", List.of("T1", "T2", "T3"), "add", List.of(term("Пенза", "K2"))));

        assertThat(fresh.getTerms()).containsExactly(new Term(CITY, "Город", "Пенза", true));
    }

    @Test
    void invalidReferencesDebrisAndEmptyChangesAreIgnoredSoNothingIsLost() {
        Map<String, Object> ops = Map.of(
                "remove", List.of("T9", "мусор"),
                "change", List.of(Map.of("term", "T7", "value", "Х"), Map.of("term", "T1"), Map.of("term", "T1", "value", "}"), "не объект"),
                "add", List.of(term("}", "K2"), term("  ", "K3"), "мусор"));

        assertThat(correct("???", ops)).isEqualTo(previous);
    }

    @Test
    void correctionThatLeavesNothingGivesNoConditions() {
        assertThat(correct("убери всё", Map.of("remove", List.of("T1", "T2", "T3"))).isEmpty()).isTrue();
    }

    @Test
    void unresolvedTermGetsItsKeyFromACorrectionAndKeepsItsValue() {
        Term lost = new Term(null, null, "54", false);
        llm.on("edit_conditions", Map.of("change", List.of(Map.of("term", "T1", "key", "K1"))));

        Conditions result = parse("54 — ТБ", keys, new Conditions(List.of(lost)));

        assertThat(result.getTerms()).containsExactly(new Term(ZTB, "ТБ", "Поволжский банк", false));
    }

    @Test
    void unresolvedKeyInAChangeLeavesTheKeyAsItWas() {
        Conditions result = correct("не знаю", Map.of("change", List.of(Map.of("term", "T1", "key", "unclear"))));

        assertThat(result).isEqualTo(previous);
    }
}
