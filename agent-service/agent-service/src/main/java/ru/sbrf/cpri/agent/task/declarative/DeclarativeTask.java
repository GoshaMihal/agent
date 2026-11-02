package ru.sbrf.cpri.agent.task.declarative;

import java.util.List;
import java.util.Set;
import ru.sbrf.cpri.agent.enums.Scope;
import ru.sbrf.cpri.agent.task.spi.ClarificationHandler;
import ru.sbrf.cpri.agent.task.spi.QuestionDefinition;
import ru.sbrf.cpri.agent.task.spi.StageDefinition;
import ru.sbrf.cpri.agent.task.spi.StepFunction;
import ru.sbrf.cpri.agent.task.spi.TaskDefinition;
import ru.sbrf.cpri.agent.task.spi.TaskSpec;

/** Типовая задача, собранная из описания: в реестр попадает как обычная задача. */
final class DeclarativeTask implements TaskDefinition {

    private final TaskSpec spec;
    private final List<StageDefinition> stages;
    private final List<StepFunction> steps;
    private final List<QuestionDefinition> questions;
    private final ClarificationHandler clarification;

    DeclarativeTask(TaskSpec spec, List<StageDefinition> stages, List<StepFunction> steps, List<QuestionDefinition> questions,
            ClarificationHandler clarification) {
        this.spec = spec;
        this.stages = List.copyOf(stages);
        this.steps = List.copyOf(steps);
        this.questions = List.copyOf(questions);
        this.clarification = clarification;
    }

    @Override
    public String id() {
        return spec.getId();
    }

    @Override
    public String title() {
        return spec.getTitle();
    }

    @Override
    public String description() {
        return spec.getDescription();
    }

    @Override
    public String serviceId() {
        return spec.getServiceId();
    }

    @Override
    public List<StageDefinition> stages() {
        return stages;
    }

    @Override
    public List<StepFunction> steps() {
        return steps;
    }

    @Override
    public List<QuestionDefinition> questions() {
        return questions;
    }

    /** У одноэтапной задачи «завершить этап» и «завершить задачу» — одно и то же, поэтому остаётся одно намерение. */
    @Override
    public Set<Scope> finishIntents() {
        return stages.size() == 1 ? Set.of(Scope.TASK) : Set.of(Scope.STAGE, Scope.TASK);
    }

    @Override
    public ClarificationHandler clarification() {
        return clarification;
    }
}
