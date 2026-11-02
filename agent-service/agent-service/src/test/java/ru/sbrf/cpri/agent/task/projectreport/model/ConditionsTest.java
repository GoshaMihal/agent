package ru.sbrf.cpri.agent.task.projectreport.model;

import static org.assertj.core.api.Assertions.assertThat;
import static ru.sbrf.cpri.agent.support.FakeProjects.CITY;
import static ru.sbrf.cpri.agent.support.FakeProjects.STREET;
import static ru.sbrf.cpri.agent.support.FakeProjects.ZTB;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ConditionsTest {

    private static Term city(String value) {
        return new Term(CITY, "Город", value, false);
    }

    private static Term street(String value) {
        return new Term(STREET, "Улица", value, true);
    }

    @Test
    void stateRoundTripKeepsTermsAndTheirGuessedFlag() {
        Conditions original = new Conditions(List.of(city("Самара"), street("Ленина"), city("Казань")));

        Conditions restored = Conditions.fromState(original.toState());

        assertThat(restored).isEqualTo(original);
        assertThat(restored.getTerms().get(1).isGuessed()).isTrue();
    }

    @Test
    void stateSavedByTheGroupedVersionIsFlattenedSoOldSessionsKeepWorking() {
        Object oldState = List.of(List.of(termState(CITY, "Город", "Самара"), termState(STREET, "Улица", "Ленина")), List.of(termState(CITY, "Город", "Казань")));

        Conditions restored = Conditions.fromState(oldState);

        assertThat(restored.getTerms()).extracting(Term::getValue).containsExactly("Самара", "Ленина", "Казань");
    }

    private static Map<String, Object> termState(String keyName, String keyLabel, String value) {
        return Map.of("keyName", keyName, "keyLabel", keyLabel, "value", value, "guessed", false);
    }

    @Test
    void missingOrBrokenStateMeansNoConditions() {
        assertThat(Conditions.fromState(null).isEmpty()).isTrue();
        assertThat(Conditions.fromState("не условия").isEmpty()).isTrue();
        assertThat(Conditions.empty().toState()).isEmpty();
    }

    @Test
    void sameKeyAndValueIsKeptOnceWhateverTheCase() {
        Conditions conditions = new Conditions(List.of(city("Самара"), city("самара"), street("Ленина"), city("Казань")));

        assertThat(conditions.getTerms()).containsExactly(city("Самара"), street("Ленина"), city("Казань"));
    }

    @Test
    void sameValueUnderDifferentKeysAreDifferentConditions() {
        Conditions conditions = new Conditions(List.of(city("Ленина"), street("Ленина")));

        assertThat(conditions.getTerms()).hasSize(2);
    }

    @Test
    void keyNamesAreDistinctResolvedAndInOrderOfAppearance() {
        Conditions conditions = new Conditions(List.of(street("Ленина"), city("Самара"), city("Казань"), new Term(null, null, "54", false),
                new Term(ZTB, "ТБ", "Поволжский банк", false)));

        assertThat(conditions.keyNames()).containsExactly(STREET, CITY, ZTB);
    }

    @Test
    void termsWithoutAKeyAreUnresolved() {
        Term lost = new Term(null, null, "54", false);
        Conditions conditions = new Conditions(List.of(city("Самара"), lost));

        assertThat(conditions.hasUnresolved()).isTrue();
        assertThat(conditions.unresolved()).containsExactly(lost);
        assertThat(new Conditions(List.of(city("Самара"))).hasUnresolved()).isFalse();
    }
}
