package ru.sbrf.cpri.agent.task.inspection;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.inspection.model.Catalog;
import ru.sbrf.cpri.agent.task.inspection.model.Group;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionBatch;
import ru.sbrf.cpri.agent.task.inspection.model.Part;
import ru.sbrf.cpri.agent.task.inspection.model.Step;

/** Все тексты пользователю, которые задаёт код: модель только понимает текст, но не сочиняет ответы. */
@Component
public class InspectionTexts {

    /** После скольких безуспешных кругов по одному пункту подсказывать, что его можно пропустить. */
    public static final int SKIP_HINT_AFTER_ATTEMPTS = 2;

    public String noInspections() {
        return "Пока нет ни одного доступного обследования.";
    }

    public String inspectionNotRecognized(List<String> names) {
        return "Не понял, какое обследование вы имеете в виду. Доступные: " + String.join(", ", names) + ".";
    }

    public String selectFirst() {
        return "Сначала назовите обследование, которое хотите заполнять.";
    }

    public String started(String name, int filled, int total) {
        return "Начинаем обследование «" + name + "». Уже заполнено шагов: " + filled + " из " + total
                + ". Называйте шаги и значения в свободном порядке.";
    }

    public String resumed(String name, int filled, int total) {
        return "Продолжаем обследование «" + name + "». Уже заполнено шагов: " + filled + " из " + total
                + ". Называйте шаги и значения в свободном порядке.";
    }

    /** Что можно ответить на шаг: варианты для выбора, число с единицей, дата или произвольный текст. */
    public String answerHint(Step step) {
        String prefix = "Для шага " + stepRef(step);
        return switch (step.getType()) {
            case SELECT -> prefix + " варианты: " + String.join("; ", step.getOptions()) + ".";
            case NUMBER -> prefix + " нужно число" + (step.getUnit() == null ? "" : " (" + step.getUnit() + ")") + ".";
            case DATE -> prefix + " нужна дата.";
            case TEXT -> prefix + " ответ — произвольный текст.";
        };
    }

    public String nameTheStepToAskAbout() {
        return "Назовите шаг, про который спрашиваете, — подскажу варианты ответа.";
    }

    public String nothingRecognized() {
        return "Не нашёл в сообщении шагов и значений. Назовите, пожалуйста, шаг и его значение.";
    }

    /** Вопрос уточнения по виду; после ряда безуспешных повторов добавляется предложение пропустить пункт. */
    public String question(String kind, Part part, Step step, List<Step> candidates, Map<String, String> filled) {
        String said = part == null ? null : part.getValue();
        String text = switch (kind) {
            case ClarificationKinds.CHOOSE_STEP -> candidates.isEmpty()
                    ? "Не нашёл шаг «" + part.mention() + "». Назовите, пожалуйста, шаг точнее."
                    : "Не уверен, какой шаг вы имели в виду под «" + part.mention() + "». Похожие шаги:\n"
                            + candidates.stream().map(c -> "— " + stepRef(c)
                                    + (filled.containsKey(c.getId()) ? " — сейчас: «" + filled.get(c.getId()) + "»" : ""))
                                    .collect(Collectors.joining("\n"))
                            + "\nУкажите шаг из списка или назовите другой — можно сразу с новым значением.";
            case ClarificationKinds.ASK_OPTION -> (said == null
                    ? "Для шага " + stepRef(step) + " выберите один из вариантов: "
                    : "Значение «" + said + "» не подходит для шага " + stepRef(step) + ". Выберите один из вариантов: ")
                    + String.join("; ", step.getOptions()) + ".";
            case ClarificationKinds.ASK_NUMBER -> "Для шага " + stepRef(step) + " нужно число" + (step.getUnit() == null ? "" : " (" + step.getUnit() + ")")
                    + "." + (said == null ? "" : " «" + said + "» — не число.") + " Назовите, пожалуйста, число.";
            default -> said == null
                    ? "Назовите, пожалуйста, значение для шага " + stepRef(step) + "."
                    : "Не понял, подходит ли «" + said + "» для шага " + stepRef(step) + ". Назовите, пожалуйста, значение.";
        };
        if (part != null && part.getAttempts() >= SKIP_HINT_AFTER_ATTEMPTS) {
            text += "\nЕсли затрудняетесь с ответом — этот пункт можно пропустить.";
        }
        return text;
    }

    public String saved(Map<String, String> saved, Catalog catalog) {
        if (saved.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder("Записал:\n");
        saved.forEach((stepId, value) -> sb.append("— ").append(catalog.step(stepId).getQuestion()).append(": ").append(value).append('\n'));
        return sb.toString();
    }

    /** Итог пакета: записано, пропущено, заметки и незаполненное в группах, которых коснулись. */
    public String summary(InspectionBatch batch, Catalog catalog, Map<String, String> filled) {
        StringBuilder sb = new StringBuilder(batch.getSaved().isEmpty() ? "Ничего нового не записал.\n" : saved(batch.getSaved(), catalog));
        if (!batch.getSkipped().isEmpty()) {
            sb.append("Пропустил: «").append(String.join("», «", batch.getSkipped())).append("».\n");
        }
        batch.getNotices().forEach(n -> sb.append(n).append('\n'));
        for (Group group : catalog.groups()) {
            List<String> unfilled = group.getSteps().stream().filter(s -> !filled.containsKey(s.getId())).map(Step::getQuestion).toList();
            if (!unfilled.isEmpty() && unfilled.size() < group.getSteps().size()) {
                sb.append("В группе «").append(group.getName()).append("» не заполнено: ").append(String.join("; ", unfilled)).append(".\n");
            }
        }
        return sb.toString().trim();
    }

    /** Подтверждение завершения: «да» завершает обследование, любые новые значения возвращают к заполнению. */
    public String finishQuestion(List<String> groupNames) {
        String list = "«" + String.join("», «", groupNames) + "»";
        String done = groupNames.size() > 1 ? "Группы " + list + " заполнены полностью." : "Группа " + list + " заполнена полностью.";
        return done + " Завершить обследование? Ответьте «да» или продолжайте называть шаги и значения.";
    }

    public String continuing() {
        return "Хорошо, продолжаем. Называйте следующие шаги и значения.";
    }

    public String finished(String name, int savedTotal) {
        return "Спасибо! За эту сессию сохранил " + answersCount(savedTotal) + " для обследования «" + name + "». Обследование завершено.";
    }

    public String alreadyFilled(Step step, String existing) {
        return "Шаг " + stepRef(step) + " уже заполнен: «" + existing + "». Чтобы изменить значение, скажите об этом явно.";
    }

    /** «вопрос» (группа «X»). */
    public static String stepRef(Step step) {
        return "«" + step.getQuestion() + "» (группа «" + step.getGroupName() + "»)";
    }

    /** "1 ответ", "2 ответа", "5 ответов", "11 ответов", "21 ответ". */
    public static String answersCount(int n) {
        int mod100 = n % 100;
        int mod10 = n % 10;
        String word = mod100 >= 11 && mod100 <= 14 ? "ответов" : mod10 == 1 ? "ответ" : mod10 >= 2 && mod10 <= 4 ? "ответа" : "ответов";
        return n + " " + word;
    }
}
