package ru.sbrf.cpri.agent.task.projectreport.model;

import java.time.LocalDate;
import java.time.ZoneOffset;
import lombok.Value;

/** Обязательные параметры отчёта: на какую дату он строится и по какому типу проектов. Любой из них может быть ещё не назван. */
@Value
public class ReportParams {

    LocalDate reportDate;
    ReportType type;

    public static ReportParams empty() {
        return new ReportParams(null, null);
    }

    public boolean hasDate() {
        return reportDate != null;
    }

    public boolean hasType() {
        return type != null;
    }

    public boolean isComplete() {
        return hasDate() && hasType();
    }

    public ReportParams withDate(LocalDate date) {
        return new ReportParams(date, type);
    }

    public ReportParams withType(ReportType newType) {
        return new ReportParams(reportDate, newType);
    }

    /** Дата как timestamp: полночь UTC. project-service читает миллисекунды как UTC-дату, поэтому день не сдвигается. */
    public long reportDateMillis() {
        if (reportDate == null) {
            throw new IllegalStateException("Дата отчёта не названа");
        }
        return reportDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
    }
}
