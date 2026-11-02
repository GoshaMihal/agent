package ru.sbrf.cpri.agent.task.projectreport.model;

import java.time.LocalDate;
import lombok.Value;

/**
 * Что сообщение сказало о дате и типе отчёта. Не названное — null. {@code unclearDate} и {@code unclearType} — то, что модель
 * вернула, но код не принял (не дата, не тип): пользователю скажут, что это не поняли.
 */
@Value
public class ParsedReportParams {

    LocalDate date;
    ReportType type;
    String unclearDate;
    String unclearType;
}
