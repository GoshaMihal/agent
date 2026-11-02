package ru.sbrf.cpri.agent.task.projectreport.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.enums.StageState;
import ru.sbrf.cpri.agent.task.spi.SessionStateView;

class ProjectReportStateTest {

    private static ProjectReportState state(Map<String, Object> stage) {
        return new ProjectReportState(new SessionStateView("conditions", StageState.ACTIVE, Map.of("conditions", stage), null));
    }

    @Test
    void dateAndTypeAreReadBackFromTheStrings() {
        ReportParams params = state(Map.of("reportDate", "2026-06-30", "reportType", "KASSOVO-INKASSATORSKIE")).reportParams();

        assertThat(params.getReportDate()).isEqualTo(LocalDate.of(2026, 6, 30));
        assertThat(params.getType()).isEqualTo(ReportType.KASSOVO_INKASSATORSKIE);
    }

    @Test
    void missingOrBrokenDateAndTypeMeanNotNamed() {
        assertThat(state(Map.of()).reportParams()).isEqualTo(ReportParams.empty());
        assertThat(state(Map.of("reportDate", "вчера", "reportType", "MYSTERY")).reportParams()).isEqualTo(ReportParams.empty());
    }

    @Test
    void unknownOrMissingChangeInStepDataMeansUnchanged() {
        assertThat(ConditionsChange.of(Map.of())).isEqualTo(ConditionsChange.UNCHANGED);
        assertThat(ConditionsChange.of(Map.of(ConditionsChange.DATA_KEY, "что-то"))).isEqualTo(ConditionsChange.UNCHANGED);
        assertThat(ConditionsChange.of(Map.of(ConditionsChange.DATA_KEY, "CLEARED"))).isEqualTo(ConditionsChange.CLEARED);
    }
}
