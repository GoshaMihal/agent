package ru.sbrf.cpri.agent.task.declarative;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import ru.sbrf.cpri.agent.task.spi.FieldDefinition;
import ru.sbrf.cpri.agent.task.spi.OkStepOutcome;
import ru.sbrf.cpri.agent.task.spi.StepResultEntry;
import ru.sbrf.cpri.agent.task.spi.StepResults;

/** Что сделали шаги разбора полей в этом сообщении: записанное, отложенное и замечания. Из этого собирается ответ. */
final class MessageOutcomes {

    private MessageOutcomes() {
    }

    static List<RecordedValue> recorded(SpecIndex index, StepResults results) {
        List<RecordedValue> recorded = new ArrayList<>();
        for (StepResultEntry entry : results.all()) {
            if (!(entry.getOutcome() instanceof OkStepOutcome ok)) {
                continue;
            }
            if (DeclarativeSteps.RESOLVE_FIELD.equals(entry.getStepName()) && Boolean.TRUE.equals(ok.getData().get("recorded"))) {
                recorded.add(toRecorded(index, ok.getData()));
            } else if (DeclarativeSteps.SETTLE_PENDING.equals(entry.getStepName()) && ok.getData().get("recorded") instanceof List<?> list) {
                list.stream().filter(Map.class::isInstance).forEach(item -> recorded.add(toRecorded(index, cast(item))));
            }
        }
        return recorded;
    }

    /** Отложенные значения: поле, введённый текст и поля, которых не хватает для проверки. */
    static List<String> deferred(SpecIndex index, DeclarativeTexts texts, StepResults results) {
        List<String> deferred = new ArrayList<>();
        for (StepResultEntry entry : results.all()) {
            if (DeclarativeSteps.RESOLVE_FIELD.equals(entry.getStepName()) && entry.getOutcome() instanceof OkStepOutcome ok
                    && Boolean.TRUE.equals(ok.getData().get("deferred"))) {
                FieldDefinition field = index.field(String.valueOf(ok.getData().get("field")));
                List<FieldDefinition> waiting = ok.getData().get("waiting") instanceof List<?> names
                        ? names.stream().map(n -> index.field(String.valueOf(n))).toList() : List.of();
                deferred.add(texts.deferred(field, String.valueOf(ok.getData().get("raw")), waiting));
            }
        }
        return deferred;
    }

    static List<String> notices(StepResults results) {
        List<String> notices = new ArrayList<>();
        for (StepResultEntry entry : results.all()) {
            if (DeclarativeSteps.SETTLE_PENDING.equals(entry.getStepName()) && entry.getOutcome() instanceof OkStepOutcome ok
                    && ok.getData().get("notices") instanceof List<?> list) {
                list.forEach(n -> notices.add(String.valueOf(n)));
            }
        }
        return notices;
    }

    /** Модель разбирала сообщение и ничего не нашла. Ответ на уточнение поля не разбирает, поэтому там шага нет. */
    static boolean extractedNothing(StepResults results) {
        return results.find(DeclarativeSteps.EXTRACT_FIELDS, -1).isPresent()
                && !(results.data(DeclarativeSteps.EXTRACT_FIELDS, -1).get("count") instanceof Number n && n.intValue() > 0);
    }

    static Map<String, Object> recordedData(FieldDefinition field, String stageId, String label, boolean early) {
        return Map.of("recorded", true, "stage", stageId, "field", field.getName(), "label", label, "early", early);
    }

    private static RecordedValue toRecorded(SpecIndex index, Map<String, Object> data) {
        FieldDefinition field = index.field(String.valueOf(data.get("field")));
        return new RecordedValue(field.getDescription(), String.valueOf(data.get("label")), DeclarativeTexts.titleOf(index.stageOf(field.getName())),
                Boolean.TRUE.equals(data.get("early")));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> cast(Object item) {
        return (Map<String, Object>) item;
    }
}
