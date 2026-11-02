package ru.sbrf.cpri.agent.task.projectreport.report;

import static org.assertj.core.api.Assertions.assertThat;
import static ru.sbrf.cpri.agent.support.FakeProjects.CITY;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.client.dto.AggregationGosbDto;
import ru.sbrf.cpri.agent.client.dto.AggregationTbDto;
import ru.sbrf.cpri.agent.client.dto.StatusCountsDto;
import ru.sbrf.cpri.agent.task.projectreport.model.Conditions;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportParams;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportType;
import ru.sbrf.cpri.agent.task.projectreport.model.Term;

class AggregationMarkdownTest {

    private static final ReportParams PARAMS = new ReportParams(LocalDate.of(2026, 6, 30), ReportType.PEREFORMAT);
    private static final Conditions SAMARA_KAZAN = new Conditions(List.of(new Term(CITY, "Город", "Самара", false), new Term(CITY, "Город", "Казань", false)));

    private static StatusCountsDto counts(Integer onTime, Integer overdue, Integer percent) {
        return new StatusCountsDto(onTime, overdue, percent);
    }

    private static final AggregationGosbDto SAMARSKOE = new AggregationGosbDto("8592", "Самарское", 3, 2, counts(1, 0, 50), counts(1, 0, null), counts(1, 0, 50));
    private static final AggregationGosbDto TOLYATTI = new AggregationGosbDto("8634", "Тольяттинское", 1, 1, counts(0, 1, 100), counts(0, 0, null), counts(0, 1, 100));
    private static final AggregationTbDto VOLGA = new AggregationTbDto("54", "Поволжский банк", 4, 3, counts(1, 1, 67), counts(1, 0, null), counts(1, 1, 100),
            List.of(SAMARSKOE, TOLYATTI));
    private static final AggregationTbDto CENTER = new AggregationTbDto("13", "Центрально-Чернозёмный банк", 2, 2, counts(1, 0, 50), counts(0, 1, null),
            counts(1, 0, 50), List.of());

    private static String render(List<AggregationTbDto> rows) {
        return AggregationMarkdown.render(Conditions.empty(), PARAMS, rows, Map.of(), List.of());
    }

    @Test
    void reportStartsWithTheDateAndTheTypeAndNoConditionsLineWhenThereAreNone() {
        String markdown = render(List.of(VOLGA));

        assertThat(markdown).startsWith("## Отчёт по проектам на 30.06.2026\n\nТип: Объекты переформатирования\n\n| ТБ / ГОСБ |").doesNotContain("Условия:");
    }

    @Test
    void conditionsMatchesAndValuesNobodyHasAreShownAboveTheTable() {
        String markdown = AggregationMarkdown.render(SAMARA_KAZAN, PARAMS, List.of(VOLGA), Map.of("Город = Питер", List.of("Санкт-Петербург", "Ленинград")),
                List.of("Город = Атлантида"));

        assertThat(markdown).contains("Тип: Объекты переформатирования\nУсловия: Город = Самара; Город = Казань\n")
                .contains("Значения сопоставлены по смыслу: «Город = Питер» → Санкт-Петербург, Ленинград.\n")
                .contains("Не нашёл у проектов значений: Город = Атлантида.\n");
    }

    @Test
    void tableHasOneRowPerTbWithItsGosbsUnderneathAndAHeaderForEveryBlock() {
        String markdown = render(List.of(VOLGA));

        assertThat(markdown).contains("| ТБ / ГОСБ | План / к дате | Сдано | В работе | Прогноз |\n"
                + "|---|---:|---:|---:|---:|\n"
                + "| **ТБ 54 Поволжский банк** | 4 / 3 | {ok:1} / {bad:1} · 67% | {ok:1} / 0 | {ok:1} / {bad:1} · 100% |\n"
                + "| ГОСБ 8592 Самарское | 3 / 2 | {ok:1} / 0 · 50% | {ok:1} / 0 | {ok:1} / 0 · 50% |\n"
                + "| ГОСБ 8634 Тольяттинское | 1 / 1 | 0 / {bad:1} · 100% | 0 / 0 | 0 / {bad:1} · 100% |\n");
    }

    @Test
    void totalRowSumsTheTbRowsAndRecomputesThePercentFromThePlanToTheDate() {
        String markdown = render(List.of(VOLGA, CENTER));

        assertThat(markdown).contains("| **ТБ 13 Центрально-Чернозёмный банк** | 2 / 2 | {ok:1} / 0 · 50% | 0 / {bad:1} | {ok:1} / 0 · 50% |\n")
                .contains("| **Итого** | 6 / 5 | {ok:2} / {bad:1} · 60% | {ok:1} / {bad:1} | {ok:2} / {bad:1} · 60% |\n");
    }

    @Test
    void missingNumbersAreZerosAndMissingPercentIsADash() {
        AggregationTbDto bare = new AggregationTbDto("40", "Северо-Западный банк", null, null, null, null, null, null);
        AggregationTbDto noPercent = new AggregationTbDto("77", "Москва", 1, 1, counts(1, null, null), null, counts(null, 1, null), List.of());

        String markdown = render(List.of(bare, noPercent));

        assertThat(markdown).contains("| **ТБ 40 Северо-Западный банк** | 0 / 0 | 0 / 0 · — | 0 / 0 | 0 / 0 · — |\n")
                .contains("| **ТБ 77 Москва** | 1 / 1 | {ok:1} / 0 · — | 0 / 0 | 0 / {bad:1} · — |\n")
                .contains("| **Итого** | 1 / 1 | {ok:1} / 0 · 100% | 0 / 0 | 0 / {bad:1} · 100% |\n");
    }

    @Test
    void percentOfTheTotalRowIsZeroWhenNothingWasPlannedByTheDate() {
        AggregationTbDto none = new AggregationTbDto("40", "Банк", 3, 0, counts(0, 0, 0), counts(0, 0, null), counts(0, 0, 0), List.of());

        assertThat(render(List.of(none))).contains("| **Итого** | 3 / 0 | 0 / 0 · 0% | 0 / 0 | 0 / 0 · 0% |\n");
    }

    @Test
    void onlyNonZeroCountsAreHighlightedSoAnEmptyOverdueColumnDoesNotLookAlarming() {
        AggregationTbDto quiet = new AggregationTbDto("40", "Банк", 2, 2, counts(2, 0, 100), counts(0, 0, null), counts(2, 0, 100), List.of());

        assertThat(render(List.of(quiet))).contains("| **ТБ 40 Банк** | 2 / 2 | {ok:2} / 0 · 100% | 0 / 0 | {ok:2} / 0 · 100% |\n").doesNotContain("{ok:0}", "{bad:0}");
    }

    @Test
    void legendBelowTheTableExplainsTheMergedColumnsAndWhatEachColorMeans() {
        assertThat(render(List.of(VOLGA))).contains("\n\n«План / к дате» — всего и к дате отчёта; «Сдано», «В работе», «Прогноз» — {ok:в срок} / {bad:просрочено}, "
                + "у «Сдано» и «Прогноз» после «·» — процент от плана к дате.\n\n");
    }

    @Test
    void verticalBarsInNamesDoNotBreakTheTable() {
        AggregationTbDto odd = new AggregationTbDto("1", "Банк | филиал", 1, 1, counts(1, 0, 100), counts(0, 0, null), counts(1, 0, 100), null);

        assertThat(render(List.of(odd))).contains("| **ТБ 1 Банк \\| филиал** |");
    }

    @Test
    void reportEndsWithAnExplanationWhatIsCounted() {
        assertThat(render(List.of(VOLGA))).endsWith("Учтены только проекты группы «Исполнение».");
    }
}
