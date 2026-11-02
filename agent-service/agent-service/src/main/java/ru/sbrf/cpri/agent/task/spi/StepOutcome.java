package ru.sbrf.cpri.agent.task.spi;

import java.util.List;
import java.util.Map;

/** Исход шага. Технический сбой исходом не является: это исключение и повтор. */
public sealed interface StepOutcome permits OkStepOutcome, NegativeStepOutcome {

    static OkStepOutcome ok() {
        return new OkStepOutcome(Map.of(), List.of(), Map.of());
    }

    static OkStepOutcome ok(Map<String, Object> data) {
        return new OkStepOutcome(data, List.of(), Map.of());
    }

    static OkStepOutcome ok(Map<String, Object> data, Map<String, Object> statePatch) {
        return new OkStepOutcome(data, List.of(), statePatch);
    }

    /** Шаг-разбиение: элементы будут обработаны циклом по одному, последовательно. */
    static OkStepOutcome split(List<LoopItem> items, Map<String, Object> data, Map<String, Object> statePatch) {
        return new OkStepOutcome(data, items, statePatch);
    }

    static NegativeStepOutcome negative(String kind) {
        return new NegativeStepOutcome(kind, Map.of());
    }

    static NegativeStepOutcome negative(String kind, Map<String, Object> payload) {
        return new NegativeStepOutcome(kind, payload);
    }
}
