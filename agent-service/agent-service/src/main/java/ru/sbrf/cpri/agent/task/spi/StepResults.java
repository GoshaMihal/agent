package ru.sbrf.cpri.agent.task.spi;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Результаты уже выполненных шагов этого сообщения. */
public final class StepResults {

    private final List<StepResultEntry> entries;

    public StepResults(List<StepResultEntry> entries) {
        this.entries = List.copyOf(entries);
    }

    public static StepResults empty() {
        return new StepResults(List.of());
    }

    /** Исход шага, если он выполнен. Для шагов вне цикла {@code itemIndex} равен -1. */
    public Optional<StepOutcome> find(String stepName, int itemIndex) {
        return entries.stream().filter(e -> e.getStepName().equals(stepName) && e.getItemIndex() == itemIndex)
                .map(StepResultEntry::getOutcome).reduce((first, second) -> second);
    }

    /** Данные успешного шага; пустая карта, если шаг не выполнен или завершился негативным исходом. */
    public Map<String, Object> data(String stepName, int itemIndex) {
        return find(stepName, itemIndex).filter(OkStepOutcome.class::isInstance).map(o -> ((OkStepOutcome) o).getData()).orElse(Map.of());
    }

    public List<StepResultEntry> all() {
        return entries;
    }
}
