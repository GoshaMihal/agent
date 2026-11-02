package ru.sbrf.cpri.agent.task.projectreport.model;

import static org.assertj.core.api.Assertions.assertThat;
import static ru.sbrf.cpri.agent.support.FakeProjects.CITY;
import static ru.sbrf.cpri.agent.support.FakeProjects.STREET;
import static ru.sbrf.cpri.agent.support.FakeProjects.ZTB;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ConditionsEditTest {

    private static final Term SAMARA = new Term(CITY, "Город", "Самара", false);
    private static final Term LENINA = new Term(STREET, "Улица", "Ленина", true);
    private static final Term KAZAN = new Term(CITY, "Город", "Казань", false);
    private static final Term BANK = new Term(ZTB, "ТБ", "Поволжский банк", false);

    /** T1 Самара, T2 Ленина, T3 Казань. */
    private final Conditions base = new Conditions(List.of(SAMARA, LENINA, KAZAN));

    private static ConditionsEdit edit(Set<Integer> removed, Map<Integer, Term> replaced, List<Term> added) {
        return new ConditionsEdit(removed, replaced, added);
    }

    @Test
    void editWithoutChangesLeavesTheConditionsAsTheyWere() {
        ConditionsEdit nothing = edit(Set.of(), Map.of(), List.of());

        assertThat(nothing.isEmpty()).isTrue();
        assertThat(nothing.applyTo(base)).isEqualTo(base);
    }

    @Test
    void removedTermDisappearsAndTheOthersStay() {
        assertThat(edit(Set.of(1), Map.of(), List.of()).applyTo(base).getTerms()).containsExactly(SAMARA, KAZAN);
    }

    @Test
    void replacedTermKeepsItsPlaceAndNothingElseChanges() {
        Term tolyatti = new Term(CITY, "Город", "Тольятти", false);

        Conditions result = edit(Set.of(), Map.of(0, tolyatti), List.of()).applyTo(base);

        assertThat(result.getTerms()).containsExactly(tolyatti, LENINA, KAZAN);
    }

    @Test
    void addedConditionsComeAfterTheCurrentOnes() {
        Conditions result = edit(Set.of(), Map.of(), List.of(BANK)).applyTo(base);

        assertThat(result.getTerms()).containsExactly(SAMARA, LENINA, KAZAN, BANK);
    }

    @Test
    void addedConditionThatIsAlreadyThereIsNotRepeated() {
        Conditions result = edit(Set.of(), Map.of(), List.of(new Term(CITY, "Город", "казань", false), BANK)).applyTo(base);

        assertThat(result.getTerms()).containsExactly(SAMARA, LENINA, KAZAN, BANK);
    }

    @Test
    void removingEverythingAndAddingStartsOverWithTheAddedOnes() {
        Conditions result = edit(Set.of(0, 1, 2), Map.of(), List.of(BANK)).applyTo(base);

        assertThat(result.getTerms()).containsExactly(BANK);
    }

    @Test
    void removingEverythingGivesNoConditions() {
        assertThat(edit(Set.of(0, 1, 2), Map.of(), List.of()).applyTo(base).isEmpty()).isTrue();
    }

    @Test
    void positionsOutsideTheConditionsAreIgnored() {
        Conditions result = edit(Set.of(9, -1), Map.of(7, KAZAN), List.of()).applyTo(base);

        assertThat(result).isEqualTo(base);
    }
}
