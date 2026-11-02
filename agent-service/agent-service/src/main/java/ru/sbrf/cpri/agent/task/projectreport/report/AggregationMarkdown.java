package ru.sbrf.cpri.agent.task.projectreport.report;

import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import ru.sbrf.cpri.agent.client.dto.AggregationGosbDto;
import ru.sbrf.cpri.agent.client.dto.AggregationTbDto;
import ru.sbrf.cpri.agent.client.dto.StatusCountsDto;
import ru.sbrf.cpri.agent.task.projectreport.model.Conditions;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportParams;

/**
 * Сводка project-service по ТБ и ГОСБ в виде одной markdown-таблицы. Чистая функция: числа берутся из ответа сервиса, а строку
 * «Итого» считает код. Парные показатели («в срок / просрочено», «план / к дате») и процент выполнения сведены в одну ячейку, чтобы таблица
 * была уже. Ненулевой результат помечен для подсветки в чате: {@code {ok:N}} — хороший (в срок), {@code {bad:N}} — плохой (просрочено).
 */
public final class AggregationMarkdown {

    static final String NO_PERCENT = "—";
    private static final String PERCENT_SIGN = "%";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final int PERCENT = 100;
    private static final String HEADER = "| ТБ / ГОСБ | План / к дате | Сдано | В работе | Прогноз |\n|---|---:|---:|---:|---:|\n";
    private static final String LEGEND = "«План / к дате» — всего и к дате отчёта; «Сдано», «В работе», «Прогноз» — " + highlight("ok", "в срок", true) + " / "
            + highlight("bad", "просрочено", true) + ", у «Сдано» и «Прогноз» после «·» — процент от плана к дате.";

    private AggregationMarkdown() {
    }

    /**
     * {@code matches} — условие → значения проектов, подобранные по смыслу, а не дословно: пользователь видит, с чем сопоставлено его
     * слово. {@code unmatched} — условия, значений которых у проектов нет вовсе: без этой строки такое слово молча ничего не дало бы.
     */
    public static String render(Conditions conditions, ReportParams params, List<AggregationTbDto> rows, Map<String, List<String>> matches, List<String> unmatched) {
        StringBuilder md = new StringBuilder("## Отчёт по проектам на ").append(params.getReportDate().format(DATE)).append("\n\nТип: ").append(params.getType().getLabel()).append('\n');
        if (!conditions.isEmpty()) {
            md.append("Условия: ").append(ConditionsText.line(conditions)).append('\n');
        }
        if (!matches.isEmpty()) {
            md.append("Значения сопоставлены по смыслу: ").append(matches.entrySet().stream()
                    .map(e -> "«" + e.getKey() + "» → " + String.join(", ", e.getValue())).collect(Collectors.joining("; "))).append(".\n");
        }
        if (!unmatched.isEmpty()) {
            md.append("Не нашёл у проектов значений: ").append(String.join("; ", unmatched)).append(".\n");
        }
        md.append('\n').append(HEADER);
        rows.forEach(tb -> {
            md.append(row("**ТБ " + title(tb.getTb(), tb.getName()) + "**", tb.getPlan(), tb.getPlanReportDate(), tb.getProjectStatusDone(), tb.getProjectStatusInProgress(), tb.getProjectPredict()));
            List<AggregationGosbDto> gosbList = tb.getGosbList() == null ? List.of() : tb.getGosbList();
            gosbList.forEach(gosb -> md.append(row("ГОСБ " + title(gosb.getGosb(), gosb.getName()),
                    gosb.getPlan(), gosb.getPlanReportDate(), gosb.getProjectStatusDone(), gosb.getProjectStatusInProgress(), gosb.getProjectPredict())));
        });
        md.append(total(rows)).append('\n').append(LEGEND).append("\n\nУчтены только проекты группы «Исполнение».");
        return md.toString();
    }

    private static String total(List<AggregationTbDto> rows) {
        int plan = sum(rows, AggregationTbDto::getPlan);
        int planReportDate = sum(rows, AggregationTbDto::getPlanReportDate);
        int[] done = sums(rows, AggregationTbDto::getProjectStatusDone);
        int[] inProgress = sums(rows, AggregationTbDto::getProjectStatusInProgress);
        int[] predict = sums(rows, AggregationTbDto::getProjectPredict);
        return cells("**Итого**", pair(plan, planReportDate), withPercent(status(done[0], done[1]), percent(done, planReportDate) + PERCENT_SIGN),
                status(inProgress[0], inProgress[1]), withPercent(status(predict[0], predict[1]), percent(predict, planReportDate) + PERCENT_SIGN));
    }

    private static String row(String title, Integer plan, Integer planReportDate, StatusCountsDto done, StatusCountsDto inProgress, StatusCountsDto predict) {
        return cells(title, pair(number(plan), number(planReportDate)), withPercent(status(done), percentOf(done)), status(inProgress),
                withPercent(status(predict), percentOf(predict)));
    }

    private static String withPercent(String status, String percent) {
        return status + " · " + percent;
    }

    private static String pair(int first, int second) {
        return first + " / " + second;
    }

    private static String status(StatusCountsDto counts) {
        return status(number(onTime(counts)), number(overdue(counts)));
    }

    /** «в срок / просрочено»: подсвечивается только то, что не ноль, чтобы пустой столбец просрочки не выглядел тревожно. */
    private static String status(int onTime, int overdue) {
        return highlight("ok", String.valueOf(onTime), onTime > 0) + " / " + highlight("bad", String.valueOf(overdue), overdue > 0);
    }

    private static String highlight(String kind, String text, boolean on) {
        return on ? "{" + kind + ":" + text + "}" : text;
    }

    private static String cells(Object... cells) {
        return "| " + Arrays.stream(cells).map(c -> cell(String.valueOf(c))).collect(Collectors.joining(" | ")) + " |\n";
    }

    private static int sum(List<AggregationTbDto> rows, Function<AggregationTbDto, Integer> field) {
        return rows.stream().mapToInt(row -> number(field.apply(row))).sum();
    }

    private static int[] sums(List<AggregationTbDto> rows, Function<AggregationTbDto, StatusCountsDto> field) {
        return new int[] {rows.stream().mapToInt(row -> number(onTime(field.apply(row)))).sum(), rows.stream().mapToInt(row -> number(overdue(field.apply(row)))).sum()};
    }

    /** Процент от плана к дате, как считает сам сервис: (в срок + просрочено) / planReportDate; без плана — 0. */
    private static int percent(int[] counts, int planReportDate) {
        return planReportDate == 0 ? 0 : (int) Math.round((double) (counts[0] + counts[1]) * PERCENT / planReportDate);
    }

    private static String percentOf(StatusCountsDto counts) {
        return counts == null || counts.getPercent() == null ? NO_PERCENT : counts.getPercent() + PERCENT_SIGN;
    }

    private static Integer onTime(StatusCountsDto counts) {
        return counts == null ? null : counts.getOnTime();
    }

    private static Integer overdue(StatusCountsDto counts) {
        return counts == null ? null : counts.getOverdue();
    }

    private static int number(Integer value) {
        return value == null ? 0 : value;
    }

    private static String title(String number, String name) {
        return Stream.of(number, name).filter(part -> part != null && !part.isBlank()).collect(Collectors.joining(" "));
    }

    /** Вертикальная черта и перенос строки ломают таблицу. */
    private static String cell(String text) {
        return text.replace("|", "\\|").replaceAll("\\s*\\R\\s*", " ");
    }
}
