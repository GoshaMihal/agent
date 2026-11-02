package ru.sbrf.cpri.agent.task.projectreport;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.projectreport.model.Conditions;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportParams;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportType;
import ru.sbrf.cpri.agent.task.projectreport.model.Term;
import ru.sbrf.cpri.agent.task.projectreport.report.ConditionsText;

/** Все тексты пользователю, которые задаёт код: модель только понимает текст, но не сочиняет ответы. */
@Component
public class ProjectReportTexts {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    /**
     * Чего не хватает для отчёта. {@code unclearDate}/{@code unclearType} — что пользователь назвал, но не поняла; {@code hintConditions}
     * добавляет подсказку про необязательные условия по ключам: она нужна, пока пользователь ещё ничего не назвал.
     */
    public String askForParams(boolean needDate, boolean needType, boolean hintConditions, String unclearDate, String unclearType) {
        List<String> parts = new ArrayList<>();
        if (unclearDate != null) {
            parts.add("Не понял дату «" + unclearDate + "».");
        }
        if (unclearType != null) {
            parts.add("Не понял тип «" + unclearType + "».");
        }
        if (needDate && needType) {
            parts.add("Назовите дату отчёта и тип отчёта: " + typeList() + ".");
            if (hintConditions) {
                parts.add("Можно добавить значения ключей проектов, например: «город Самара, ТБ Поволжский банк».");
            }
        } else if (needDate) {
            parts.add("Назовите дату отчёта, например: «на 30 июня».");
        } else if (needType) {
            parts.add("Назовите тип отчёта: " + typeList() + ".");
        }
        return String.join(" ", parts);
    }

    public String reportDate(LocalDate date) {
        return "Дата отчёта: " + date.format(DATE) + ".";
    }

    public String reportType(ReportType type) {
        return "Тип отчёта: " + type.getLabel() + ".";
    }

    /** Все параметры названы, а условий по ключам нет: пользователь должен знать, что отчёт будет по всем проектам. */
    public String noConditionsNote() {
        return "Условий по ключам нет, отчёт будет по всем проектам.";
    }

    public String noKeys() {
        return "В project-service пока нет ключей проектов, поэтому условия по ключам не учитываю.";
    }

    /** Сообщение ничего не изменило: прежние условия, дата и тип остаются. */
    public String nothingNew(Conditions conditions, ReportParams params) {
        StringBuilder text = new StringBuilder("Новых значений не нашёл.");
        if (!conditions.isEmpty()) {
            text.append(" Условия прежние: ").append(ConditionsText.line(conditions)).append('.');
        }
        if (params.hasDate()) {
            text.append(' ').append(reportDate(params.getReportDate()));
        }
        if (params.hasType()) {
            text.append(' ').append(reportType(params.getType()));
        }
        return text.toString();
    }

    public String allRemoved() {
        return "Все условия убрал.";
    }

    /** Как поняты условия; ключ, который агент угадал, помечен, а значение без ключа названо отдельно: ключ у него спросят. */
    public String understood(Conditions conditions) {
        List<Term> terms = conditions.getTerms();
        String body = terms.size() == 1 ? "Понял условие так: " + term(terms.get(0)) + "."
                : "Понял условия так (подойдёт проект, у которого совпадёт хотя бы одно значение):\n"
                        + terms.stream().map(t -> "— " + term(t)).collect(Collectors.joining("\n"));
        List<Term> lost = conditions.unresolved();
        if (lost.isEmpty()) {
            return body;
        }
        return body + "\nНе понял, к какому ключу относится: " + lost.stream().map(t -> "«" + t.getValue() + "»").collect(Collectors.joining(", "))
                + ". Напишите, например: «" + lost.get(0).getValue() + " — это ТБ».";
    }

    public String confirmQuestion() {
        return "Строить отчёт с этими параметрами? Ответьте «да» или напишите, что поправить.";
    }

    public String declined() {
        return "Хорошо. Напишите, что поправить: условия, дату отчёта или тип.";
    }

    /** Ничего не найдено; {@code missing} — значения условий, которых нет ни у одного проекта. */
    public String projectsNotFound(List<String> missing) {
        String names = missing.isEmpty() ? "" : " Не нашёл такого значения у проектов: " + String.join("; ", missing) + ".";
        return "По этим условиям проектов не нашлось." + names + " Поправьте условия — назовите значение иначе или другой ключ.";
    }

    /** По условиям проекты нашлись, но проектов группы «Исполнение» нужного типа среди них нет. */
    public String reportEmpty() {
        return "По этим параметрам проектов группы «Исполнение» не нашлось. Поправьте условия, дату отчёта или тип.";
    }

    private static String typeList() {
        List<String> labels = Arrays.stream(ReportType.values()).map(ReportType::getLabel).toList();
        return String.join(", ", labels.subList(0, labels.size() - 1)) + " или " + labels.get(labels.size() - 1);
    }

    private static String term(Term term) {
        return ConditionsText.term(term) + (term.hasKey() && term.isGuessed() ? " (ключ угадал)" : "");
    }
}
