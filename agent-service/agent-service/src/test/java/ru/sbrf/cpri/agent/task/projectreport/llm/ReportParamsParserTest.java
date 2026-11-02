package ru.sbrf.cpri.agent.task.projectreport.llm;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.support.FakeLlm;
import ru.sbrf.cpri.agent.task.projectreport.model.ParsedReportParams;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportType;

@SuppressWarnings("unchecked")
class ReportParamsParserTest {

    private static final Clock NOVEMBER_FIRST = Clock.fixed(Instant.parse("2026-11-01T09:00:00Z"), ZoneId.of("Europe/Moscow"));

    private final FakeLlm llm = new FakeLlm();
    private final ReportParamsParser parser = new ReportParamsParser(llm, NOVEMBER_FIRST);

    private ParsedReportParams parse(Map<String, Object> args) {
        llm.on("parse_report_params", args);
        return parser.parse("сообщение");
    }

    @Test
    void dateAndTypeNamedByTheModelAreTaken() {
        ParsedReportParams parsed = parse(Map.of("report_date", "2026-06-30", "report_type", "PEREFORMAT"));

        assertThat(parsed.getDate()).isEqualTo(LocalDate.of(2026, 6, 30));
        assertThat(parsed.getType()).isEqualTo(ReportType.PEREFORMAT);
        assertThat(parsed.getUnclearDate()).isNull();
        assertThat(parsed.getUnclearType()).isNull();
        assertThat(llm.calls().get(0).getUserText()).isEqualTo("сообщение");
    }

    @Test
    void promptTellsTodayAndHowToReadRelativeDatesAndListsTheTypesWithTheirWords() {
        parse(Map.of());

        String prompt = llm.calls().get(0).getSystemPrompt();
        assertThat(prompt).contains("Сегодня 01.11.2026, воскресенье").contains("ГГГГ-ММ-ДД").contains("последний день месяца")
                .contains("PEREFORMAT — Объекты переформатирования (переформатирование, реформат)")
                .contains("KASSOVO-INKASSATORSKIE — Кассово-инкассаторские центры (КИЦ, ККЦ")
                .contains("RENOVACIY — Объекты реновации").contains("PROCHIE — Прочие объекты").contains("опечатк");
    }

    @Test
    void schemaHasNoRequiredFieldsAndOffersOnlyTheFourTypesAndNone() {
        parse(Map.of());

        Map<String, Object> schema = llm.calls().get(0).getFunction().getParameters();
        Map<String, Object> properties = (Map<String, Object>) schema.get("properties");
        assertThat((List<String>) schema.get("required")).isEmpty();
        assertThat(properties).containsOnlyKeys("report_date", "report_type");
        assertThat((List<String>) ((Map<String, Object>) properties.get("report_type")).get("enum"))
                .containsExactly("PEREFORMAT", "KASSOVO-INKASSATORSKIE", "RENOVACIY", "PROCHIE", "none");
    }

    @Test
    void whatTheModelDidNotNameIsNeitherTakenNorComplainedAbout() {
        for (Map<String, Object> args : List.of(Map.<String, Object>of(), Map.<String, Object>of("report_date", "", "report_type", "none"),
                Map.<String, Object>of("report_date", "  ", "report_type", "  "))) {
            ParsedReportParams parsed = parse(args);

            assertThat(parsed.getDate()).isNull();
            assertThat(parsed.getType()).isNull();
            assertThat(parsed.getUnclearDate()).isNull();
            assertThat(parsed.getUnclearType()).isNull();
        }
        llm.reset();
        assertThat(parser.parse("привет").getDate()).as("модель не вернула функцию").isNull();
    }

    @Test
    void dateThatIsNotARealIsoDateOrIsFarOffIsReportedAsUnclear() {
        assertThat(parse(Map.of("report_date", "вчера")).getUnclearDate()).isEqualTo("вчера");
        assertThat(parse(Map.of("report_date", "2026-02-30")).getUnclearDate()).isEqualTo("2026-02-30");
        assertThat(parse(Map.of("report_date", "1999-12-31")).getUnclearDate()).isEqualTo("1999-12-31");
        assertThat(parse(Map.of("report_date", "2101-01-01")).getUnclearDate()).isEqualTo("2101-01-01");
        assertThat(parse(Map.of("report_date", "вчера")).getDate()).isNull();
    }

    @Test
    void typeIsAcceptedByCodeOrLabelAndAnythingElseIsReportedAsUnclear() {
        assertThat(parse(Map.of("report_type", "kassovo_inkassatorskie")).getType()).isEqualTo(ReportType.KASSOVO_INKASSATORSKIE);
        assertThat(parse(Map.of("report_type", "Объекты реновации")).getType()).isEqualTo(ReportType.RENOVACIY);
        ParsedReportParams unknown = parse(Map.of("report_type", "MYSTERY"));
        assertThat(unknown.getType()).isNull();
        assertThat(unknown.getUnclearType()).isEqualTo("MYSTERY");
    }
}
