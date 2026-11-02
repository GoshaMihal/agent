package ru.sbrf.cpri.agent.engine.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/** Дополнительные поля ответа собираются из ключа {@code payload} данных шагов сообщения. */
class ReplyPayloadTest {

    @Test
    void payloadsOfSuccessfulStepsAreMergedInTheOrderOfTheStepsAndALaterStepWinsOnTheSameKey() {
        List<StepOutcome> outcomes = List.of(StepOutcome.ok(Map.of("payload", Map.of("a", 1, "b", 1))), StepOutcome.ok(Map.of("payload", Map.of("b", 2, "c", 3))));

        assertThat(ReplyPayload.collect(outcomes)).isEqualTo(Map.of("a", 1, "b", 2, "c", 3));
    }

    @Test
    void stepsWithoutPayloadNegativeOutcomesAndPayloadsThatAreNotMapsAreIgnored() {
        List<StepOutcome> outcomes = List.of(StepOutcome.ok(Map.of("reply", "текст")), StepOutcome.negative("bad", Map.of("payload", Map.of("x", 1))),
                StepOutcome.ok(Map.of("payload", "не карта")), StepOutcome.ok(Map.of("payload", Map.of("kept", true))));

        assertThat(ReplyPayload.collect(outcomes)).isEqualTo(Map.of("kept", true));
    }

    @Test
    void nothingToCollectGivesAnEmptyMapThatCannotBeChanged() {
        Map<String, Object> payload = ReplyPayload.collect(List.of(StepOutcome.ok()));

        assertThat(payload).isEmpty();
        assertThatThrownBy(() -> payload.put("a", 1)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void branchPayloadIsAddedOnTopOfTheStepsPayloadAndWinsOnTheSameKey() {
        Map<String, Object> merged = ReplyPayload.withBranch(Map.of("a", 1, "b", 1), Map.of("b", 2));

        assertThat(merged).isEqualTo(Map.of("a", 1, "b", 2));
    }
}
