package ru.sbrf.cpri.agent.task.declarative;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import ru.sbrf.cpri.agent.task.spi.FieldDefinition;
import ru.sbrf.cpri.agent.task.spi.StageSpec;
import ru.sbrf.cpri.agent.task.spi.TaskSpec;

/** Справочник по описанию задачи: этапы, поля, порядок по зависимостям, поля, принимаемые заранее. Описание уже проверено. */
final class SpecIndex {

    private final TaskSpec spec;
    private final Map<String, FieldDefinition> fields = new LinkedHashMap<>();
    private final Map<String, StageSpec> stageOfField = new LinkedHashMap<>();

    SpecIndex(TaskSpec spec) {
        this.spec = spec;
        for (StageSpec stage : spec.getStages()) {
            for (FieldDefinition field : stage.getFields()) {
                fields.put(field.getName(), field);
                stageOfField.put(field.getName(), stage);
            }
        }
    }

    TaskSpec spec() {
        return spec;
    }

    List<StageSpec> stages() {
        return spec.getStages();
    }

    StageSpec stage(String id) {
        return spec.getStages().stream().filter(s -> s.getId().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalStateException("У задачи " + spec.getId() + " нет этапа " + id));
    }

    Optional<StageSpec> next(String stageId) {
        List<StageSpec> stages = spec.getStages();
        for (int i = 0; i < stages.size() - 1; i++) {
            if (stages.get(i).getId().equals(stageId)) {
                return Optional.of(stages.get(i + 1));
            }
        }
        return Optional.empty();
    }

    boolean isLast(String stageId) {
        return next(stageId).isEmpty();
    }

    FieldDefinition field(String name) {
        FieldDefinition field = fields.get(name);
        if (field == null) {
            throw new IllegalStateException("У задачи " + spec.getId() + " нет поля " + name);
        }
        return field;
    }

    StageSpec stageOf(String field) {
        return stageOfField.get(field);
    }

    /** Поля текущего этапа и помеченные {@code acceptEarly} поля следующих этапов. Остальные поля заранее не принимаются. */
    List<FieldDefinition> accepted(String currentStageId) {
        List<FieldDefinition> accepted = new ArrayList<>();
        boolean later = false;
        for (StageSpec stage : spec.getStages()) {
            if (stage.getId().equals(currentStageId)) {
                accepted.addAll(stage.getFields());
                later = true;
            } else if (later) {
                stage.getFields().stream().filter(FieldDefinition::isAcceptEarly).forEach(accepted::add);
            }
        }
        return accepted;
    }

    /** Поля в порядке зависимостей: сначала те, от которых зависят другие; при прочих равных — как описаны. */
    List<FieldDefinition> dependencyOrder(Collection<FieldDefinition> selected) {
        List<FieldDefinition> pending = new ArrayList<>(selected);
        List<FieldDefinition> ordered = new ArrayList<>();
        Set<String> placed = new LinkedHashSet<>();
        Set<String> names = new LinkedHashSet<>();
        pending.forEach(f -> names.add(f.getName()));
        while (!pending.isEmpty()) {
            FieldDefinition next = pending.stream().filter(f -> f.getDependsOn().stream().noneMatch(d -> names.contains(d) && !placed.contains(d)))
                    .findFirst().orElse(pending.get(0));
            pending.remove(next);
            placed.add(next.getName());
            ordered.add(next);
        }
        return ordered;
    }

    /** Поля, которые прямо или через другие зависят от этого. */
    Set<String> dependents(String field) {
        Set<String> result = new LinkedHashSet<>();
        boolean grew = true;
        while (grew) {
            grew = false;
            for (FieldDefinition candidate : fields.values()) {
                boolean depends = candidate.getDependsOn().stream().anyMatch(d -> d.equals(field) || result.contains(d));
                if (depends && result.add(candidate.getName())) {
                    grew = true;
                }
            }
        }
        return result;
    }
}
