package ru.sbrf.cpri.agent.engine.impl;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.domain.dto.StepResultDto;
import ru.sbrf.cpri.agent.engine.StepResultCodec;
import ru.sbrf.cpri.agent.enums.StepOutcomeKind;
import ru.sbrf.cpri.agent.kafka.dto.StepCommandEvent;
import ru.sbrf.cpri.agent.task.spi.LoopItem;
import ru.sbrf.cpri.agent.task.spi.NegativeStepOutcome;
import ru.sbrf.cpri.agent.task.spi.OkStepOutcome;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;
import ru.sbrf.cpri.agent.util.JsonUtils;

/** Исход шага ↔ запись step_results: по сохранённому исходу завершённый шаг при повторе не выполняется заново. */
@Component
public class StepResultCodecImpl implements StepResultCodec {

    @Override
    public StepResultDto encode(StepCommandEvent cmd, StepOutcome outcome, Instant startedAt) {
        StepResultDto dto = StepResultDto.builder().messageId(cmd.getMessageId()).stepIndex(cmd.getStepIndex())
                .itemIndex(cmd.getItemIndex()).stepName(cmd.getStepName()).attempt(cmd.getAttempt()).startedAt(startedAt)
                .finishedAt(Instant.now()).build();
        Map<String, Object> json = new LinkedHashMap<>();
        if (outcome instanceof OkStepOutcome ok) {
            dto.setOutcomeKind(StepOutcomeKind.OK);
            json.put("data", ok.getData());
            json.put("items", ok.getItems());
            json.put("statePatch", ok.getStatePatch());
        } else if (outcome instanceof NegativeStepOutcome negative) {
            dto.setOutcomeKind(StepOutcomeKind.NEGATIVE);
            dto.setNegativeKind(negative.getKind());
            json.put("payload", negative.getPayload());
        }
        dto.setResult(JsonUtils.toJson(json));
        return dto;
    }

    @Override
    @SuppressWarnings("unchecked")
    public StepOutcome decode(StepResultDto dto) {
        Map<String, Object> json = JsonUtils.toMap(dto.getResult());
        if (dto.getOutcomeKind() == StepOutcomeKind.NEGATIVE) {
            return StepOutcome.negative(dto.getNegativeKind(), (Map<String, Object>) json.getOrDefault("payload", Map.of()));
        }
        List<LoopItem> items = new ArrayList<>();
        for (Object raw : (List<Object>) json.getOrDefault("items", List.of())) {
            Map<String, Object> item = (Map<String, Object>) raw;
            items.add(new LoopItem((String) item.get("kind"), (Map<String, Object>) item.getOrDefault("payload", Map.of())));
        }
        return new OkStepOutcome((Map<String, Object>) json.getOrDefault("data", Map.of()), items,
                (Map<String, Object>) json.getOrDefault("statePatch", Map.of()));
    }
}
