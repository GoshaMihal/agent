package ru.sbrf.cpri.agent.task.projectreport;

import static org.assertj.core.api.Assertions.assertThat;
import static ru.sbrf.cpri.agent.support.FakeProjects.CITY;
import static ru.sbrf.cpri.agent.support.FakeProjects.STREET;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.task.projectreport.model.Conditions;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportParams;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportType;
import ru.sbrf.cpri.agent.task.projectreport.model.Term;

class ProjectReportTextsTest {

    private final ProjectReportTexts texts = new ProjectReportTexts();

    private static Term city(String value, boolean guessed) {
        return new Term(CITY, "Город", value, guessed);
    }

    @Test
    void oneConditionIsShownAsOneLineAndGuessedKeyIsMarked() {
        assertThat(texts.understood(new Conditions(List.of(city("Самара", false))))).isEqualTo("Понял условие так: Город = Самара.");
        assertThat(texts.understood(new Conditions(List.of(new Term(STREET, "Улица", "Ленина", true))))).isEqualTo("Понял условие так: Улица = Ленина (ключ угадал).");
    }

    @Test
    void severalConditionsAreListedAndAnyOfThemIsEnough() {
        Conditions conditions = new Conditions(List.of(city("Самара", false), new Term(STREET, "Улица", "Ленина", true), city("Казань", false)));

        assertThat(texts.understood(conditions)).isEqualTo("Понял условия так (подойдёт проект, у которого совпадёт хотя бы одно значение):\n"
                + "— Город = Самара\n— Улица = Ленина (ключ угадал)\n— Город = Казань");
    }

    @Test
    void termsWithoutAKeyAreNamedAndTheUserIsAskedForTheKey() {
        Conditions conditions = new Conditions(List.of(city("Самара", false), new Term(null, null, "54", false)));

        String text = texts.understood(conditions);

        assertThat(text).contains("«54» (ключ не определён)").endsWith("Не понял, к какому ключу относится: «54». Напишите, например: «54 — это ТБ».");
    }

    @Test
    void fixedPhrasesForTheStagesOfTheDialog() {
        assertThat(texts.confirmQuestion()).isEqualTo("Строить отчёт с этими параметрами? Ответьте «да» или напишите, что поправить.");
        assertThat(texts.declined()).isEqualTo("Хорошо. Напишите, что поправить: условия, дату отчёта или тип.");
        assertThat(texts.noKeys()).contains("нет ключей");
        assertThat(texts.allRemoved()).isEqualTo("Все условия убрал.");
        assertThat(texts.noConditionsNote()).isEqualTo("Условий по ключам нет, отчёт будет по всем проектам.");
        assertThat(texts.reportDate(LocalDate.of(2026, 6, 30))).isEqualTo("Дата отчёта: 30.06.2026.");
        assertThat(texts.reportType(ReportType.RENOVACIY)).isEqualTo("Тип отчёта: Объекты реновации.");
        assertThat(texts.reportEmpty()).startsWith("По этим параметрам проектов группы «Исполнение» не нашлось.");
    }

    @Test
    void nothingNewRepeatsWhatIsKnown() {
        Conditions samara = new Conditions(List.of(city("Самара", false)));

        assertThat(texts.nothingNew(samara, ReportParams.empty())).isEqualTo("Новых значений не нашёл. Условия прежние: Город = Самара.");
        assertThat(texts.nothingNew(Conditions.empty(), new ReportParams(LocalDate.of(2026, 6, 30), ReportType.PROCHIE)))
                .isEqualTo("Новых значений не нашёл. Дата отчёта: 30.06.2026. Тип отчёта: Прочие объекты.");
    }

    @Test
    void askForParamsNamesWhatIsMissingAndWhatWasNotUnderstood() {
        assertThat(texts.askForParams(true, true, false, null, null)).isEqualTo("Назовите дату отчёта и тип отчёта: Объекты переформатирования, "
                + "Кассово-инкассаторские центры, Объекты реновации или Прочие объекты.");
        assertThat(texts.askForParams(true, true, true, null, null)).endsWith(" Можно добавить значения ключей проектов, например: «город Самара, ТБ Поволжский банк».");
        assertThat(texts.askForParams(true, false, true, null, null)).isEqualTo("Назовите дату отчёта, например: «на 30 июня».");
        assertThat(texts.askForParams(false, true, true, null, null)).startsWith("Назовите тип отчёта: Объекты переформатирования,");
        assertThat(texts.askForParams(true, true, false, "вчера", "мистерия")).startsWith("Не понял дату «вчера». Не понял тип «мистерия». Назовите дату отчёта и тип отчёта:");
        assertThat(texts.askForParams(false, false, true, null, null)).isEmpty();
    }

    @Test
    void notFoundNamesTheValuesNobodyHasAndAdvisesToChangeThem() {
        assertThat(texts.projectsNotFound(List.of("Город = Питер"))).isEqualTo("По этим условиям проектов не нашлось. Не нашёл такого значения у проектов: "
                + "Город = Питер. Поправьте условия — назовите значение иначе или другой ключ.");
        assertThat(texts.projectsNotFound(List.of())).isEqualTo("По этим условиям проектов не нашлось. Поправьте условия — назовите значение иначе или другой ключ.");
    }
}
