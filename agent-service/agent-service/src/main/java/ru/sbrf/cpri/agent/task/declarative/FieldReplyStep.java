package ru.sbrf.cpri.agent.task.declarative;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ru.sbrf.cpri.agent.task.spi.CollectedValues;
import ru.sbrf.cpri.agent.task.spi.FieldDefinition;
import ru.sbrf.cpri.agent.task.spi.StageSpec;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepFunction;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/**
 * Шаг field_reply: ответ на сообщение диалога этапа. Что записано (и что заранее, для будущих этапов), что отложено до
 * проверки, замечания и просьба указать следующее обязательное поле с вариантами. Когда указывать нечего, подтверждение или
 * автозавершение добавляет сам переход этапа.
 */
final class FieldReplyStep implements StepFunction {

    private final SpecIndex index;
    private final DeclarativeTexts texts;

    FieldReplyStep(SpecIndex index, DeclarativeTexts texts) {
        this.index = index;
        this.texts = texts;
    }

    @Override
    public String name() {
        return DeclarativeSteps.FIELD_REPLY;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        StageSpec stage = index.stage(ctx.getStageId());
        CollectedValues values = FieldStates.collected(index, ctx.getState());
        List<String> parts = new ArrayList<>();
        List<RecordedValue> recorded = MessageOutcomes.recorded(index, ctx.getResults());
        if (!recorded.isEmpty()) {
            parts.add(texts.recorded(recorded));
        }
        parts.addAll(MessageOutcomes.deferred(index, texts, ctx.getResults()));
        parts.addAll(MessageOutcomes.notices(ctx.getResults()));
        List<FieldDefinition> missing = FieldStates.missing(index, stage, values);
        if (parts.isEmpty() && MessageOutcomes.extractedNothing(ctx.getResults()) && !values.names().isEmpty() && !missing.isEmpty()) {
            parts.add(texts.nothingRecognized());
        }
        Map<String, Object> data = new LinkedHashMap<>();
        if (!missing.isEmpty()) {
            FieldPrompt prompt = FieldPrompt.of(texts, missing.get(0), values);
            parts.add(prompt.getText());
            data.put("options", prompt.optionData());
        }
        if (parts.isEmpty()) {
            return StepOutcome.ok();
        }
        data.put("reply", String.join(" ", parts));
        return StepOutcome.ok(data);
    }
}
