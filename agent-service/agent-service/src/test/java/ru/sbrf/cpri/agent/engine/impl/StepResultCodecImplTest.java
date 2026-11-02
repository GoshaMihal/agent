package ru.sbrf.cpri.agent.engine.impl;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.domain.dto.StepResultDto;
import ru.sbrf.cpri.agent.engine.StepResultCodec;
import ru.sbrf.cpri.agent.enums.StepOutcomeKind;
import ru.sbrf.cpri.agent.kafka.dto.StepCommandEvent;
import ru.sbrf.cpri.agent.task.spi.OkStepOutcome;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;
import ru.sbrf.cpri.agent.util.JsonUtils;

/** Исход шага хранится в {@code step_results.result} обычным json, без дополнительной упаковки. */
class StepResultCodecImplTest {

    private final StepResultCodec codec = new StepResultCodecImpl();
    private final StepCommandEvent cmd = new StepCommandEvent(UUID.randomUUID(), UUID.randomUUID(), 1, -1, "build_report", 1);

    @Test
    void storesOkOutcomeAsPlainJson() {
        StepOutcome outcome = StepOutcome.ok(Map.of("reply", "Отчёт готов"), Map.of("reportDate", "2026-06-30"));

        StepResultDto stored = codec.encode(cmd, outcome, Instant.now());

        assertThat(stored.getResult()).startsWith("{").contains("Отчёт готов");
        Map<String, Object> json = JsonUtils.toMap(stored.getResult());
        assertThat(json).containsOnlyKeys("data", "items", "statePatch");
        assertThat(json.get("data")).isEqualTo(Map.of("reply", "Отчёт готов"));
        assertThat(json.get("statePatch")).isEqualTo(Map.of("reportDate", "2026-06-30"));
    }

    @Test
    void storesNegativeOutcomePayloadAsPlainJson() {
        StepResultDto stored = codec.encode(cmd, StepOutcome.negative("report_empty", Map.of("why", "нет проектов")), Instant.now());

        assertThat(JsonUtils.toMap(stored.getResult())).containsOnlyKeys("payload");
        assertThat(stored.getNegativeKind()).isEqualTo("report_empty");
        assertThat(codec.decode(stored)).isEqualTo(StepOutcome.negative("report_empty", Map.of("why", "нет проектов")));
    }

    @Test
    void roundTripsLargeCyrillicData() {
        String report = "Самара — Казань. ".repeat(100_000);

        StepResultDto stored = codec.encode(cmd, StepOutcome.ok(Map.of("reply", report)), Instant.now());
        OkStepOutcome decoded = (OkStepOutcome) codec.decode(stored);

        assertThat(decoded.getData()).containsEntry("reply", report);
    }

    @Test
    void decodesMissingResultAsEmptyOutcome() {
        StepResultDto empty = StepResultDto.builder().outcomeKind(StepOutcomeKind.OK).build();

        OkStepOutcome decoded = (OkStepOutcome) codec.decode(empty);

        assertThat(decoded.getData()).isEmpty();
        assertThat(decoded.getItems()).isEmpty();
        assertThat(decoded.getStatePatch()).isEmpty();
    }
}
