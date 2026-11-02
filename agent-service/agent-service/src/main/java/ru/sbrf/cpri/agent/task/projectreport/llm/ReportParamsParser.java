package ru.sbrf.cpri.agent.task.projectreport.llm;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.domain.model.LlmCall;
import ru.sbrf.cpri.agent.service.client.LlmGateway;
import ru.sbrf.cpri.agent.task.projectreport.model.ParsedReportParams;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportType;
import ru.sbrf.cpri.agent.util.Args;
import ru.sbrf.cpri.agent.util.Schemas;

/**
 * Дата и тип отчёта из сообщения пользователя (parse_report_params). Дату модель переводит в {@code ГГГГ-ММ-ДД}, опираясь на
 * сегодняшнюю дату из промпта («вчера», «конец июня»); тип она выбирает из четырёх, понимая опечатки и синонимы. Ответ проверяет
 * код: что не дата или не тип, того сообщение «не поняло», а не молча теряет.
 */
@Component
@RequiredArgsConstructor
public class ReportParamsParser {

    public static final String FUNCTION = "parse_report_params";
    static final String NONE = "none";
    /** Разумные границы года: отсекают нули и мусор вроде 0001-01-01, которые модель иногда возвращает вместо отказа. */
    private static final int MIN_YEAR = 2000;
    private static final int MAX_YEAR = 2100;
    private static final Locale RU = Locale.forLanguageTag("ru");
    private static final DateTimeFormatter TODAY = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final LlmGateway llm;
    private final Clock clock;

    public ParsedReportParams parse(String text) {
        List<String> typeChoices = new ArrayList<>(Arrays.stream(ReportType.values()).map(ReportType::getCode).toList());
        typeChoices.add(NONE);
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("report_date", Schemas.string("Дата отчёта в формате ГГГГ-ММ-ДД; пусто, если пользователь дату не называл"));
        properties.put("report_type", Schemas.oneOf(typeChoices, "Код типа отчёта или none, если пользователь тип не называл"));
        Map<String, Object> args = llm.call(LlmCall.of(prompt(), text, Schemas.function(FUNCTION, "Достаёт дату и тип отчёта по проектам", properties)));
        String rawDate = Args.text(args, "report_date");
        String rawType = Args.text(args, "report_type");
        LocalDate date = rawDate == null ? null : date(rawDate);
        ReportType type = rawType == null || NONE.equalsIgnoreCase(rawType) ? null : ReportType.fromText(rawType).orElse(null);
        boolean typeUnclear = rawType != null && !NONE.equalsIgnoreCase(rawType) && type == null;
        return new ParsedReportParams(date, type, rawDate != null && date == null ? rawDate : null, typeUnclear ? rawType : null);
    }

    private static LocalDate date(String raw) {
        try {
            LocalDate date = LocalDate.parse(raw);
            return date.getYear() < MIN_YEAR || date.getYear() > MAX_YEAR ? null : date;
        } catch (DateTimeException e) {
            return null;
        }
    }

    private String prompt() {
        LocalDate today = LocalDate.now(clock);
        return "Пользователь составляет отчёт по проектам и называет два параметра: дату отчёта и тип отчёта. Достань их из сообщения.\n"
                + "Сегодня " + today.format(TODAY) + ", " + today.getDayOfWeek().getDisplayName(TextStyle.FULL, RU) + ".\n"
                + "Дата отчёта — день, на который строится отчёт, в формате ГГГГ-ММ-ДД. Правила: год не назван — текущий; назван месяц без числа "
                + "(«на июнь», «за июнь») — последний день месяца; «сегодня», «вчера», «конец квартала», «конец года» считай от сегодняшней даты. "
                + "Если пользователь дату не называл, верни пустую строку. Не путай дату отчёта с номерами и годами в названиях.\n"
                + "Тип отчёта — один из четырёх (код — название (как его называют в разговоре)):\n"
                + Arrays.stream(ReportType.values()).map(t -> t.getCode() + " — " + t.getLabel() + " (" + t.getHints() + ")").collect(Collectors.joining("\n"))
                + "\nПользователь говорит по-русски, мог ошибиться при наборе или назвать тип своими словами: выбери подходящий по смыслу, "
                + "исправляя опечатки и ошибки распознавания речи. Если тип не назван или по смыслу не подходит ни один — верни none. "
                + "Ничего не выдумывай.";
    }
}
