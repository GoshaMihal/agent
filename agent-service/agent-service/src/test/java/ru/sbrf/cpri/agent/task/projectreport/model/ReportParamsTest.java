package ru.sbrf.cpri.agent.task.projectreport.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ReportParamsTest {

    private static final LocalDate JUNE_30 = LocalDate.of(2026, 6, 30);

    @Test
    void paramsAreCompleteOnlyWithBothTheDateAndTheType() {
        ReportParams empty = ReportParams.empty();

        assertThat(empty.isComplete()).isFalse();
        assertThat(empty.hasDate()).isFalse();
        assertThat(empty.hasType()).isFalse();
        assertThat(empty.withDate(JUNE_30).isComplete()).isFalse();
        assertThat(empty.withType(ReportType.PROCHIE).isComplete()).isFalse();
        assertThat(empty.withDate(JUNE_30).withType(ReportType.PROCHIE).isComplete()).isTrue();
    }

    @Test
    void withMethodsReturnNewParamsAndKeepTheOtherField() {
        ReportParams full = new ReportParams(JUNE_30, ReportType.PEREFORMAT);

        ReportParams later = full.withDate(LocalDate.of(2026, 7, 1));

        assertThat(full.getReportDate()).isEqualTo(JUNE_30);
        assertThat(later.getReportDate()).isEqualTo(LocalDate.of(2026, 7, 1));
        assertThat(later.getType()).isEqualTo(ReportType.PEREFORMAT);
        assertThat(full.withType(ReportType.RENOVACIY).getReportDate()).isEqualTo(JUNE_30);
    }

    @Test
    void timestampIsMidnightUtcOfTheDaySoProjectServiceReadsTheSameDate() {
        assertThat(new ReportParams(JUNE_30, ReportType.PROCHIE).reportDateMillis()).isEqualTo(1782777600000L);
        assertThat(java.time.Instant.ofEpochMilli(new ReportParams(JUNE_30, null).reportDateMillis()).toString()).isEqualTo("2026-06-30T00:00:00Z");
    }

    @Test
    void timestampWithoutADateIsAProgrammingError() {
        assertThatThrownBy(() -> ReportParams.empty().reportDateMillis()).isInstanceOf(IllegalStateException.class);
    }
}
