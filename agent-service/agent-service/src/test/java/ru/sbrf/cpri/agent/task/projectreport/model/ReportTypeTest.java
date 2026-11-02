package ru.sbrf.cpri.agent.task.projectreport.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class ReportTypeTest {

    @Test
    void fourTypesCarryTheCodeTheEndpointExpectsAndARussianLabel() {
        assertThat(ReportType.values()).extracting(ReportType::getCode)
                .containsExactly("PEREFORMAT", "KASSOVO-INKASSATORSKIE", "RENOVACIY", "PROCHIE");
        assertThat(ReportType.values()).extracting(ReportType::getLabel).containsExactly("Объекты переформатирования",
                "Кассово-инкассаторские центры", "Объекты реновации", "Прочие объекты");
    }

    @Test
    void codeIsFoundWhateverTheCaseAndWithEitherDashOrUnderscore() {
        assertThat(ReportType.fromText("pereformat")).contains(ReportType.PEREFORMAT);
        assertThat(ReportType.fromText("KASSOVO-INKASSATORSKIE")).contains(ReportType.KASSOVO_INKASSATORSKIE);
        assertThat(ReportType.fromText(" kassovo_inkassatorskie ")).contains(ReportType.KASSOVO_INKASSATORSKIE);
    }

    @Test
    void labelIsFoundWithoutRegardToCaseAndYo() {
        assertThat(ReportType.fromText("объекты реновации")).contains(ReportType.RENOVACIY);
        assertThat(ReportType.fromText("ПРОЧИЕ ОБЪЕКТЫ")).contains(ReportType.PROCHIE);
    }

    @Test
    void unknownBlankOrMissingTextIsNoType() {
        assertThat(ReportType.fromText("none")).isEqualTo(Optional.empty());
        assertThat(ReportType.fromText("  ")).isEqualTo(Optional.empty());
        assertThat(ReportType.fromText(null)).isEqualTo(Optional.empty());
        assertThat(ReportType.fromText("реформат")).as("синонимы подбирает модель, не код").isEqualTo(Optional.empty());
    }

    @Test
    void codeOfTheTypeIsTheWayBackFromTheState() {
        for (ReportType type : ReportType.values()) {
            assertThat(ReportType.fromText(type.getCode())).contains(type);
        }
    }
}
