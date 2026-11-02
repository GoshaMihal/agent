package ru.sbrf.cpri.agent.task.projectreport.model;

import static org.assertj.core.api.Assertions.assertThat;
import static ru.sbrf.cpri.agent.support.FakeProjects.CITY;
import static ru.sbrf.cpri.agent.support.FakeProjects.STREET;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ConditionEvaluatorTest {

    private static final Term SAMARA = new Term(CITY, "Город", "Самара", false);
    private static final Term KAZAN = new Term(CITY, "Город", "Казань", false);
    private static final Term LENINA = new Term(STREET, "Улица", "Ленина", false);

    private final Map<String, Map<String, List<String>>> projects = new LinkedHashMap<>();

    {
        projects.put("p1", Map.of(CITY, List.of("Самара"), STREET, List.of("Ленина")));
        projects.put("p2", Map.of(CITY, List.of("Самара"), STREET, List.of("Садовая")));
        projects.put("p3", Map.of(CITY, List.of("Казань"), STREET, List.of("Ленина")));
        projects.put("p4", Map.of(CITY, List.of("Самара")));
        projects.put("p5", Map.of(CITY, List.of("Тольятти"), STREET, List.of("Садовая")));
    }

    private static Map<Term, Set<String>> accepted() {
        return Map.of(SAMARA, Set.of("Самара"), KAZAN, Set.of("Казань"), LENINA, Set.of("Ленина"));
    }

    @Test
    void projectMatchingAtLeastOneConditionIsTakenInTheOrderOfProjects() {
        Conditions conditions = new Conditions(List.of(KAZAN, SAMARA));

        assertThat(ConditionEvaluator.matching(conditions, projects, accepted())).containsExactly("p1", "p2", "p3", "p4");
    }

    @Test
    void conditionsOfDifferentKeysAreAlsoAlternatives() {
        Conditions conditions = new Conditions(List.of(KAZAN, LENINA));

        assertThat(ConditionEvaluator.matching(conditions, projects, accepted())).containsExactly("p1", "p3");
    }

    @Test
    void anyOfTheAcceptedValuesOfAKeyIsEnough() {
        Conditions conditions = new Conditions(List.of(SAMARA));
        Map<Term, Set<String>> accepted = Map.of(SAMARA, Set.of("Самара", "Самарская область"));
        projects.put("p6", Map.of(CITY, List.of("Самарская область")));

        assertThat(ConditionEvaluator.matching(conditions, projects, accepted)).containsExactly("p1", "p2", "p4", "p6");
    }

    @Test
    void projectWithoutTheKeyOrWithoutAcceptedValuesDoesNotMatch() {
        Conditions conditions = new Conditions(List.of(LENINA));

        assertThat(ConditionEvaluator.matching(conditions, projects, accepted())).containsExactly("p1", "p3");
        assertThat(ConditionEvaluator.matching(conditions, projects, Map.of(LENINA, Set.of()))).isEmpty();
        assertThat(ConditionEvaluator.matching(conditions, projects, Map.of())).as("значения терма не найдены").isEmpty();
    }

    @Test
    void unresolvedTermMatchesNothingButDoesNotSpoilTheOthers() {
        Term lost = new Term(null, null, "54", false);

        assertThat(ConditionEvaluator.matching(new Conditions(List.of(lost)), projects, accepted())).isEmpty();
        assertThat(ConditionEvaluator.matching(new Conditions(List.of(SAMARA, lost)), projects, accepted())).containsExactly("p1", "p2", "p4");
        assertThat(ConditionEvaluator.matching(Conditions.empty(), projects, accepted())).isEmpty();
    }
}
