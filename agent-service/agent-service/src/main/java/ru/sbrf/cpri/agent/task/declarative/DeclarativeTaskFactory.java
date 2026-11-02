package ru.sbrf.cpri.agent.task.declarative;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.service.client.LlmGateway;
import ru.sbrf.cpri.agent.task.spi.ActionDefinition;
import ru.sbrf.cpri.agent.task.spi.ActionRequest;
import ru.sbrf.cpri.agent.task.spi.QuestionDefinition;
import ru.sbrf.cpri.agent.task.spi.QuestionSpec;
import ru.sbrf.cpri.agent.task.spi.StageDefinition;
import ru.sbrf.cpri.agent.task.spi.StageSpec;
import ru.sbrf.cpri.agent.task.spi.StepChain;
import ru.sbrf.cpri.agent.task.spi.StepFunction;
import ru.sbrf.cpri.agent.task.spi.TaskDefinition;
import ru.sbrf.cpri.agent.task.spi.TaskSpec;

/**
 * Собирает задачу из описания {@link TaskSpec}: поля, зависимости, варианты, подтверждение, действие этапа, вопросы. Автор
 * задачи объявляет бин {@code TaskDefinition}, созданный этой фабрикой, и пишет только описание и клиентов своего домена.
 */
@Component
public class DeclarativeTaskFactory {

    private final LlmGateway llm;
    private final DeclarativeTexts texts;

    public DeclarativeTaskFactory(LlmGateway llm, DeclarativeTexts texts) {
        this.llm = llm;
        this.texts = texts;
    }

    public TaskDefinition create(TaskSpec spec) {
        TaskSpecValidator.validate(spec);
        SpecIndex index = new SpecIndex(spec);
        FieldResolver resolver = new FieldResolver(llm);
        DeclarativeBranches branches = new DeclarativeBranches(index, texts);
        List<StageDefinition> stages = spec.getStages().stream().<StageDefinition>map(s -> new DeclarativeStage(index, s, branches, texts)).toList();
        QuestionSteps questionSteps = new QuestionSteps(index, llm, texts);
        List<StepFunction> steps = new ArrayList<>(List.of(new ExtractFieldsStep(index, llm), new ResolveFieldStep(index, resolver),
                new SettlePendingStep(index, resolver, texts), new FieldReplyStep(index, texts), new ComposeResultStep(index),
                new EnterNextStageStep(index, texts)));
        steps.addAll(questionSteps.all());
        spec.getStages().forEach(stage -> steps.addAll(requestSteps(index, stage)));
        return new DeclarativeTask(spec, stages, steps, spec.getQuestions().stream().map(DeclarativeTaskFactory::toDefinition).toList(),
                new DeclarativeClarificationHandler(index, llm, texts));
    }

    private static List<StepFunction> requestSteps(SpecIndex index, StageSpec stage) {
        List<StepFunction> steps = new ArrayList<>();
        ActionDefinition action = stage.getAction();
        if (action == null) {
            return steps;
        }
        List<String> earlier = new ArrayList<>();
        for (ActionRequest request : action.getRequests()) {
            steps.add(new ActionRequestStep(index, stage, request, earlier));
            earlier.add(request.getName());
        }
        return steps;
    }

    private static QuestionDefinition toDefinition(QuestionSpec question) {
        List<String> chain = new ArrayList<>();
        if (!question.getParams().isEmpty()) {
            chain.add(DeclarativeSteps.EXTRACT_PARAMS);
        }
        if (question.getSource() != null) {
            chain.add(DeclarativeSteps.FETCH_DATA);
        }
        chain.add(DeclarativeSteps.COMPOSE_ANSWER);
        return new QuestionDefinition(question.getName(), question.getDescription(), new StepChain(chain));
    }
}
