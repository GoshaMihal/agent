package ru.sbrf.cpri.agent.task.projectreport.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static ru.sbrf.cpri.agent.support.FakeProjects.CITY;
import static ru.sbrf.cpri.agent.support.FakeProjects.STREET;
import static ru.sbrf.cpri.agent.support.FakeProjects.ZTB;

import java.time.LocalDate;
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

@SuppressWarnings("unchecked")
class ConditionsParserTest {

    private final FakeLlm llm = new FakeLlm();
    private final ConditionsParser parser = new ConditionsParser(llm);
    private final List<ProjectKeyDto> keys = FakeProjects.defaultKeys();

    private Conditions parse(String text, List<ProjectKeyDto> keys, Conditions previous) {
        return parser.parse(text, keys, previous, ReportParams.empty());
    }

    private static Map<String, Object> term(String value, String key) {
        return Map.of("value", value, "key", key);
    }

    @Test
    void termsAreFlatAndKeysAreTakenFromTheListByTheirNumbers() {
        llm.on("parse_conditions", Map.of("terms", List.of(term("Самара", "K2"), term("Ленина", "K3"), term("Казань", "K2"))));

        Conditions conditions = parse("город Самара и Ленина или город Казань", keys, Conditions.empty());

        assertThat(conditions.getTerms()).containsExactly(new Term(CITY, "Город", "Самара", false), new Term(STREET, "Улица", "Ленина", true),
                new Term(CITY, "Город", "Казань", false));
        assertThat(llm.calls().get(0).getUserText()).isEqualTo("город Самара и Ленина или город Казань");
    }

    @Test
    void conjunctionsAreNotMeaningfulSoThePromptSaysEveryValueIsAnIndependentCondition() {
        llm.on("parse_conditions", Map.of());

        parse("Самара и Казань", keys, Conditions.empty());

        assertThat(llm.calls().get(0).getSystemPrompt()).contains("«и», «или» и запятая ничего не значат").contains("совпало хотя бы одно").doesNotContain("групп");
    }

    @Test
    void reportTypeAndDateAlreadyTakenFromTheMessageAreNamedSoTheirWordsAreNotTakenForKeyValues() {
        llm.on("parse_conditions", Map.of());

        parser.parse("Самара, переформатирование", keys, Conditions.empty(), new ReportParams(LocalDate.of(2026, 6, 30), ReportType.PEREFORMAT));

        assertThat(llm.calls().get(0).getSystemPrompt()).contains("Тип отчёта уже взят из сообщения отдельно: Объекты переформатирования (переформатирование, реформат)")
                .contains("Дата отчёта уже взята из сообщения отдельно: 30.06.2026").contains("Слова, которыми пользователь назвал тип или дату, в условия не включай");
    }

    @Test
    void promptSaysNothingAboutTheReportParamsThatAreNotNamedYet() {
        llm.on("parse_conditions", Map.of());

        parse("Самара", keys, Conditions.empty());

        assertThat(llm.calls().get(0).getSystemPrompt()).doesNotContain("уже взят").doesNotContain("уже взята");
    }

    @Test
    void reportDateAndTypeAreNotConditions() {
        llm.on("parse_conditions", Map.of());

        parse("Самара на 30 июня, переформатирование", keys, Conditions.empty());

        assertThat(llm.calls().get(0).getSystemPrompt()).contains("Дата отчёта и тип отчёта — не значения ключей");
    }

    @Test
    void unknownOrUnclearKeyLeavesTheTermWithoutAKey() {
        llm.on("parse_conditions", Map.of("terms", List.of(term("54", "unclear"), term("Москва", "K99"))));

        Conditions conditions = parse("54 и Москва", keys, Conditions.empty());

        assertThat(conditions.unresolved()).extracting(Term::getValue).containsExactly("54", "Москва");
        assertThat(conditions.hasUnresolved()).isTrue();
    }

    @Test
    void promptListsKeysWithKnownValuesAndSchemaOffersOnlyThemAndUnclear() {
        llm.on("parse_conditions", Map.of());

        parse("Самара", keys, Conditions.empty());

        var call = llm.calls().get(0);
        assertThat(call.getSystemPrompt()).contains("K1: ТБ (значения: Поволжский банк; Центрально-Чернозёмный банк; Северо-Западный банк)")
                .contains("K2: Город").contains("K3: Улица").doesNotContain("Текущие условия");
        Map<String, Object> schema = call.getFunction().getParameters();
        assertThat((List<String>) schema.get("required")).containsExactly("terms");
        var termSchema = (Map<String, Object>) ((Map<String, Object>) ((Map<String, Object>) schema.get("properties")).get("terms")).get("items");
        assertThat((List<String>) termSchema.get("required")).containsExactlyInAnyOrder("value", "key");
        assertThat((Map<String, Object>) termSchema.get("properties")).as("пометку «ключ угадан» ставит код, модель о ней не спрашивают").doesNotContainKey("key_named");
        var keyProperty = (Map<String, Object>) ((Map<String, Object>) termSchema.get("properties")).get("key");
        assertThat((List<String>) keyProperty.get("enum")).containsExactly("K1", "K2", "K3", "unclear");
    }

    @Test
    void debrisBlankValuesAndRepeatsAreDropped() {
        llm.on("parse_conditions", Map.of("terms", List.of(term("Самара", "K2"), term("Самара", "K2"), term("}", "K2"), term("  ", "K3"), "мусор")));

        Conditions conditions = parse("Самара", keys, Conditions.empty());

        assertThat(conditions.getTerms()).containsExactly(new Term(CITY, "Город", "Самара", true));
    }

    @Test
    void nothingNamedMeansNoConditions() {
        llm.on("parse_conditions", Map.of("terms", List.of()));

        assertThat(parse("привет", keys, Conditions.empty()).isEmpty()).isTrue();
        llm.reset();
        assertThat(parse("привет", keys, Conditions.empty()).isEmpty()).as("модель не вернула функцию").isTrue();
    }

    @Test
    void dictionaryKeyValuesAreMentionedOnlyWhenTheKeyHasAny() {
        llm.on("parse_conditions", Map.of());

        parse("x", List.of(new ProjectKeyDto("1", ZTB, "ТБ", List.of()), new ProjectKeyDto("2", CITY, "Город", null)), Conditions.empty());

        assertThat(llm.calls().get(0).getSystemPrompt()).contains("K1: ТБ\n").contains("K2: Город\n");
    }

    @Test
    void keyIsNamedWhenAWordOfItsLabelStandsInTheMessage() {
        llm.on("parse_conditions", call -> Map.of("terms", List.of(term("Самара", "K2"))));

        assertThat(guessed("город Самара")).isFalse();
        assertThat(guessed("проекты в городе Самара")).isFalse();
        assertThat(guessed("Самара")).as("название ключа не сказано").isTrue();
        assertThat(guessed("Самарский банк и Самара")).isTrue();
    }

    @Test
    void shortAndCompoundLabelsAreFoundToo() {
        llm.on("parse_conditions", Map.of("terms", List.of(term("Поволжский банк", "K1"), term("Ц1", "K4"))));
        List<ProjectKeyDto> withFinancing = new java.util.ArrayList<>(keys);
        withFinancing.add(new ProjectKeyDto("k4", "Component_b54f", "Источник финансирования", List.of()));

        Conditions named = parse("ТБ Поволжский банк, источник финансирования Ц1", withFinancing, Conditions.empty());
        Conditions bare = parse("Поволжский банк, Ц1", withFinancing, Conditions.empty());

        assertThat(named.getTerms()).extracting(Term::isGuessed).containsExactly(false, false);
        assertThat(bare.getTerms()).extracting(Term::isGuessed).containsExactly(true, true);
    }

    @Test
    void severalValuesOfOneKeyAreSeveralConditionsAndProjectsOfAnyOfThemFit() {
        llm.on("parse_conditions", Map.of("terms", List.of(term("Самара", "K2"), term("Тольятти", "K2"))));

        Conditions conditions = parse("Самара и Тольятти", keys, Conditions.empty());

        assertThat(conditions.getTerms()).containsExactly(new Term(CITY, "Город", "Самара", true), new Term(CITY, "Город", "Тольятти", true));
    }

    @Test
    void codeFromTheKeyDictionaryIsReplacedByItsLabelBecauseProjectsCarryLabels() {
        llm.on("parse_conditions", Map.of("terms", List.of(term("54", "K1"), term("Северо-Западный банк", "K1"), term("77", "K1"))));

        Conditions conditions = parse("ТБ 54, Северо-Западный банк, 77", keys, Conditions.empty());

        assertThat(conditions.getTerms()).extracting(Term::getValue).containsExactly("Поволжский банк", "Северо-Западный банк", "77");
    }

    private boolean guessed(String message) {
        return parse(message, keys, Conditions.empty()).getTerms().get(0).isGuessed();
    }

    @Test
    void keyNameThatTheModelLeftInTheValueIsCutOff() {
        llm.on("parse_conditions", Map.of("terms", List.of(term("ТБ 54", "K1"), term("город Самара", "K2"), term("улицу Ленина", "K3"))));

        Conditions conditions = parse("ТБ 54, город Самара, улицу Ленина", keys, Conditions.empty());

        assertThat(conditions.getTerms()).extracting(Term::getValue).containsExactlyInAnyOrder("Поволжский банк", "Самара", "Ленина");
        assertThat(conditions.getTerms()).extracting(Term::isGuessed).containsOnly(false);
    }

    @Test
    void valueThatIsOnlyTheKeyNameOrDoesNotStartWithItStaysAsItWas() {
        llm.on("parse_conditions", Map.of("terms", List.of(term("Город", "K2"), term("Ленина город", "K3"), term("Поволжский банк", "K1"))));

        Conditions conditions = parse("x", keys, Conditions.empty());

        assertThat(conditions.getTerms()).extracting(Term::getValue).containsExactlyInAnyOrder("Город", "Ленина город", "Поволжский банк");
    }
}
