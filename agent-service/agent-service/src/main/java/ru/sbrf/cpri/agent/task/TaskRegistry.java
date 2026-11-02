package ru.sbrf.cpri.agent.task;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.engine.PlatformStep;
import ru.sbrf.cpri.agent.task.spi.StageDefinition;
import ru.sbrf.cpri.agent.task.spi.StepChain;
import ru.sbrf.cpri.agent.task.spi.StepFunction;
import ru.sbrf.cpri.agent.task.spi.TaskDefinition;

/** Реестр задач: собирается из бинов {@link TaskDefinition} модулей доменов и проверяется при старте. */
@Component
public class TaskRegistry {

    private final Map<String, TaskDefinition> tasks = new LinkedHashMap<>();

    public TaskRegistry(List<TaskDefinition> definitions) {
        Set<String> platformNames = Set.of(PlatformStep.DETECT_INTENT, PlatformStep.RESOLVE_CLARIFICATION);
        for (TaskDefinition task : definitions) {
            if (tasks.putIfAbsent(task.id(), task) != null) {
                throw new IllegalStateException("Задача " + task.id() + " описана дважды");
            }
            validate(task, platformNames);
        }
    }

    public List<TaskDefinition> all() {
        return List.copyOf(tasks.values());
    }

    public Optional<TaskDefinition> find(String id) {
        return Optional.ofNullable(tasks.get(id));
    }

    public TaskDefinition require(String id) {
        return find(id).orElseThrow(() -> new IllegalStateException("Неизвестная задача " + id));
    }

    public StageDefinition stage(TaskDefinition task, String stageId) {
        return task.stages().stream().filter(s -> s.id().equals(stageId)).findFirst()
                .orElseThrow(() -> new IllegalStateException("У задачи " + task.id() + " нет этапа " + stageId));
    }

    public StageDefinition firstStage(TaskDefinition task) {
        return task.stages().get(0);
    }

    public Optional<StageDefinition> nextStage(TaskDefinition task, String stageId) {
        List<StageDefinition> stages = task.stages();
        for (int i = 0; i < stages.size() - 1; i++) {
            if (stages.get(i).id().equals(stageId)) {
                return Optional.of(stages.get(i + 1));
            }
        }
        return Optional.empty();
    }

    public Optional<StepFunction> function(TaskDefinition task, String name) {
        return task.steps().stream().filter(s -> s.name().equals(name)).findFirst();
    }

    private static void validate(TaskDefinition task, Set<String> platformNames) {
        if (task.stages().isEmpty()) {
            throw new IllegalStateException("У задачи " + task.id() + " нет этапов");
        }
        Set<String> known = task.steps().stream().map(StepFunction::name).collect(java.util.stream.Collectors.toSet());
        known.addAll(platformNames);
        known.add(StepChain.LOOP);
        task.stages().forEach(stage -> {
            stage.dialogChain().getSteps().forEach(step -> require(task, stage.id(), step, known));
            stage.executionChain(ru.sbrf.cpri.agent.enums.Scope.STAGE).getSteps().forEach(step -> require(task, stage.id(), step, known));
            stage.executionChain(ru.sbrf.cpri.agent.enums.Scope.TASK).getSteps().forEach(step -> require(task, stage.id(), step, known));
        });
        task.questions().forEach(q -> q.getSteps().getSteps().forEach(step -> require(task, q.getName(), step, known)));
    }

    private static void require(TaskDefinition task, String where, String step, Set<String> known) {
        if (!known.contains(step)) {
            throw new IllegalStateException("Задача " + task.id() + ", " + where + ": шаг " + step + " не описан");
        }
    }
}
