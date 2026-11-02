package ru.sbrf.cpri.agent.task.inspection;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.task.inspection.model.Catalog;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionBatch;
import ru.sbrf.cpri.agent.task.inspection.model.Part;
import ru.sbrf.cpri.agent.task.inspection.model.Step;
import ru.sbrf.cpri.agent.support.InspectionFixtures;

class InspectionTextsTest {

    private final InspectionTexts texts = new InspectionTexts();
    private final Catalog catalog = InspectionFixtures.catalog();
    private final Step select = catalog.step("st-2");
    private final Step number = catalog.step("st-1");

    @Test
    void answersCountUsesRussianPlurals() {
        assertThat(InspectionTexts.answersCount(1)).isEqualTo("1 ответ");
        assertThat(InspectionTexts.answersCount(2)).isEqualTo("2 ответа");
        assertThat(InspectionTexts.answersCount(5)).isEqualTo("5 ответов");
        assertThat(InspectionTexts.answersCount(11)).isEqualTo("11 ответов");
        assertThat(InspectionTexts.answersCount(21)).isEqualTo("21 ответ");
        assertThat(InspectionTexts.answersCount(0)).isEqualTo("0 ответов");
    }

    @Test
    void questionTextDependsOnKindAndAddsSkipOfferAfterRepeatedAttempts() {
        Part part = Part.of("покрытие паркет", "покрытие", null, "паркет", false);

        String option = texts.question(ClarificationKinds.ASK_OPTION, part, select, List.of(), Map.of());
        String numberQuestion = texts.question(ClarificationKinds.ASK_NUMBER, Part.of("толщина много", "толщина", null, "много", false), number, List.of(), Map.of());
        String ask = texts.question(ClarificationKinds.ASK_TEXT, Part.of("комментарий", "комментарий", null, null, false), catalog.step("st-3"), List.of(), Map.of());
        String notFound = texts.question(ClarificationKinds.CHOOSE_STEP, part, null, List.of(), Map.of());
        String choose = texts.question(ClarificationKinds.CHOOSE_STEP, part, null, List.of(select, number), Map.of("st-2", "Бетон"));
        String hinted = texts.question(ClarificationKinds.ASK_OPTION, part.withAttempts(2), select, List.of(), Map.of());

        assertThat(option).isEqualTo("Значение «паркет» не подходит для шага «Тип покрытия» (группа «Крыльцо»). Выберите один из вариантов: Плитка; Бетон.");
        assertThat(numberQuestion).contains("нужно число (мм)").contains("«много» — не число");
        assertThat(ask).isEqualTo("Назовите, пожалуйста, значение для шага «Комментарий» (группа «Крыльцо»).");
        assertThat(notFound).isEqualTo("Не нашёл шаг «покрытие». Назовите, пожалуйста, шаг точнее.");
        assertThat(choose).contains("Похожие шаги:").contains("— «Тип покрытия» (группа «Крыльцо») — сейчас: «Бетон»");
        assertThat(option).doesNotContain("можно пропустить");
        assertThat(hinted).endsWith("Если затрудняетесь с ответом — этот пункт можно пропустить.");
    }

    @Test
    void summaryListsSavedSkippedNoticesAndUnfilledInTouchedGroups() {
        InspectionBatch batch = new InspectionBatch(Map.of("st-1", "40"), List.of("цвет стен"), List.of("уже заполнено"), List.of());

        String summary = texts.summary(batch, catalog, Map.of("st-1", "40"));

        assertThat(summary).isEqualTo("Записал:\n— Укажите толщину основания: 40\nПропустил: «цвет стен».\nуже заполнено\n"
                + "В группе «Крыльцо» не заполнено: Тип покрытия; Комментарий.");
        assertThat(texts.summary(new InspectionBatch(Map.of(), List.of(), List.of(), List.of()), catalog, Map.of())).isEqualTo("Ничего нового не записал.");
        assertThat(texts.saved(Map.of(), catalog)).isEmpty();
    }

    @Test
    void confirmationAndServiceTexts() {
        assertThat(texts.finishQuestion(List.of("Крыльцо"))).startsWith("Группа «Крыльцо» заполнена полностью. Завершить обследование?");
        assertThat(texts.finishQuestion(List.of("Крыльцо", "Козырёк"))).startsWith("Группы «Крыльцо», «Козырёк» заполнены полностью.");
        assertThat(texts.started("Крыльцо", 0, 4)).contains("Начинаем обследование «Крыльцо»");
        assertThat(texts.resumed("Крыльцо", 2, 4)).contains("Продолжаем обследование «Крыльцо». Уже заполнено шагов: 2 из 4");
        assertThat(texts.alreadyFilled(number, "30")).contains("уже заполнен: «30»");
        assertThat(texts.finished("Крыльцо", 3)).isEqualTo("Спасибо! За эту сессию сохранил 3 ответа для обследования «Крыльцо». Обследование завершено.");
        assertThat(texts.noInspections()).isNotBlank();
        assertThat(texts.selectFirst()).isNotBlank();
        assertThat(texts.continuing()).startsWith("Хорошо, продолжаем");
    }
}
