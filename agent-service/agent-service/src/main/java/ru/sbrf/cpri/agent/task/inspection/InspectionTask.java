package ru.sbrf.cpri.agent.task.inspection;

import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.enums.Scope;
import ru.sbrf.cpri.agent.task.spi.ClarificationHandler;
import ru.sbrf.cpri.agent.task.spi.QuestionDefinition;
import ru.sbrf.cpri.agent.task.spi.StageDefinition;
import ru.sbrf.cpri.agent.task.spi.StepChain;
import ru.sbrf.cpri.agent.task.spi.StepFunction;
import ru.sbrf.cpri.agent.task.spi.TaskDefinition;

/**
 * Задача «Заполнение обследования» (FILL_INSPECTION). Два этапа: выбор обследования (автозавершение без подтверждения) и
 * бесконечное заполнение. Единственный вопрос задачи — «варианты ответа у шага». Вопрос «прогресс» не входит в задачу:
 * прогресс фронт берёт из inspections-service.
 */
@Component
public class InspectionTask implements TaskDefinition {

    public static final String ID = "FILL_INSPECTION";

    private final List<StageDefinition> stages;
    private final List<StepFunction> steps;
    private final InspectionClarificationHandler clarification;

    public InspectionTask(SelectInspectionStage select, FillInspectionStage fill, List<InspectionStep> steps,
            InspectionClarificationHandler clarification) {
        this.stages = List.of(select, fill);
        this.steps = List.copyOf(steps);
        this.clarification = clarification;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String title() {
        return "Заполнение обследования";
    }

    @Override
    public String description() {
        return "заполнение обследования: выбрать обследование и диктовать шаги и значения голосом или текстом";
    }

    @Override
    public String serviceId() {
        return "inspections-service";
    }

    @Override
    public List<StageDefinition> stages() {
        return stages;
    }

    @Override
    public List<StepFunction> steps() {
        return steps;
    }

    /** Второй этап последний, поэтому «завершить этап» совпадает с «завершить задачу» и отдельно не предлагается. */
    @Override
    public Set<Scope> finishIntents() {
        return Set.of(Scope.TASK);
    }

    @Override
    public List<QuestionDefinition> questions() {
        return List.of(new QuestionDefinition(InspectionSteps.OPTIONS_QUESTION,
                "пользователь спрашивает, какие варианты ответа у шага обследования или что в нём указывать "
                        + "(например, «какие бывают состояния кровли?»), но не называет значение",
                StepChain.of(InspectionSteps.STEP_OPTIONS)));
    }

    @Override
    public ClarificationHandler clarification() {
        return clarification;
    }
}
