package ru.sbrf.cpri.agent.task.projectreport.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static ru.sbrf.cpri.agent.support.FakeProjects.CITY;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.support.FakeLlm;
import ru.sbrf.cpri.agent.task.projectreport.model.Term;

class KeyValueMatcherTest {

    private final FakeLlm llm = new FakeLlm();
    private final KeyValueMatcher matcher = new KeyValueMatcher(llm);
    private final Term piter = new Term(CITY, "Город", "Питер", false);

    @Test
    void sameValueIgnoringCaseSpacesAndYoNeedsNoModel() {
        List<String> real = List.of("Самара", "Берёзовский", "Казань");

        assertThat(matcher.match(new Term(CITY, "Город", "  самара ", false), real)).containsExactly("Самара");
        assertThat(matcher.match(new Term(CITY, "Город", "березовский", false), real)).containsExactly("Берёзовский");
        assertThat(llm.calls()).isEmpty();
    }

    @Test
    void otherWordingIsMatchedByTheModelAmongTheRealValues() {
        llm.on("match_key_values", Map.of("values", List.of("V2")));

        var accepted = matcher.match(piter, List.of("Самара", "Санкт-Петербург", "Казань"));

        assertThat(accepted).containsExactly("Санкт-Петербург");
        var call = llm.calls().get(0);
        assertThat(call.isMatching()).isTrue();
        assertThat(call.getUserText()).isEqualTo("Ключ «Город», значение пользователя: «Питер»");
        assertThat(call.getSystemPrompt()).contains("V1: Самара").contains("V2: Санкт-Петербург").contains("V3: Казань");
    }

    @Test
    void unknownNumbersAndNothingFoundGiveNoValues() {
        llm.on("match_key_values", Map.of("values", List.of("V9", "мусор")));
        assertThat(matcher.match(piter, List.of("Самара", "Казань"))).isEmpty();

        llm.on("match_key_values", Map.of());
        assertThat(matcher.match(piter, List.of("Самара", "Казань"))).isEmpty();
    }

    @Test
    void noRealValuesMeansNoModelCall() {
        assertThat(matcher.match(piter, List.of())).isEmpty();
        assertThat(matcher.match(piter, List.of("  "))).isEmpty();
        assertThat(llm.calls()).isEmpty();
    }

    @Test
    void longListsAreAskedInChunksAndTheAnswersAreUnited() {
        List<String> real = new ArrayList<>();
        for (int i = 1; i <= KeyValueMatcher.CHUNK_SIZE * 2 + 5; i++) {
            real.add("Город " + i);
        }
        llm.on("match_key_values", call -> Map.of("values", List.of("V1")));

        var accepted = matcher.match(piter, real);

        assertThat(llm.count("match_key_values")).isEqualTo(3);
        assertThat(accepted).containsExactlyInAnyOrder("Город 1", "Город " + (KeyValueMatcher.CHUNK_SIZE + 1), "Город " + (KeyValueMatcher.CHUNK_SIZE * 2 + 1));
    }

    @Test
    void repeatedRealValuesAreAskedOnce() {
        llm.on("match_key_values", Map.of("values", List.of("V1")));

        matcher.match(piter, List.of("Самара", "Самара", "Самара"));

        assertThat(llm.calls().get(0).getSystemPrompt().lines().filter(l -> l.startsWith("V")).count()).isEqualTo(1);
    }

    @Test
    void promptForbidsOtherObjectsEvenWhenTheWordsLookAlike() {
        llm.on("match_key_values", Map.of());

        matcher.match(piter, List.of("Екатеринбург", "Самара"));

        assertThat(llm.calls().get(0).getSystemPrompt()).contains("ДРУГОЙ объект").contains("Если сомневаешься — не включай").contains("«Питер» — «Санкт-Петербург»");
    }
}
