package ru.sbrf.cpri.agent.task.declarative;

import java.util.ArrayList;
import java.util.List;
import ru.sbrf.cpri.agent.enums.Scope;
import ru.sbrf.cpri.agent.task.spi.ActionDefinition;
import ru.sbrf.cpri.agent.task.spi.ActionRequest;
import ru.sbrf.cpri.agent.task.spi.BranchHandler;
import ru.sbrf.cpri.agent.task.spi.CollectedValues;
import ru.sbrf.cpri.agent.task.spi.ExitDecision;
import ru.sbrf.cpri.agent.task.spi.FieldDefinition;
import ru.sbrf.cpri.agent.task.spi.ItemChains;
import ru.sbrf.cpri.agent.task.spi.SessionStateView;
import ru.sbrf.cpri.agent.task.spi.StageDefinition;
import ru.sbrf.cpri.agent.task.spi.StageSpec;
import ru.sbrf.cpri.agent.task.spi.StepChain;
import ru.sbrf.cpri.agent.task.spi.Transition;

/**
 * Типовой этап с реализациями по умолчанию. Диалог: извлечь поля, проверить ожидающие значения, ответить. Когда обязательные
 * поля заполнены, {@code requiresConfirmation} выбирает просьбу подтвердить или автозавершение. Выход по просьбе заблокирован,
 * пока поля не заполнены (подсказка перечисляет пустые), а завершить всю задачу можно на последнем этапе. Выполнение: запросы
 * действия, сообщение о результате и, если за этапом есть следующий, сообщение о нём.
 */
final class DeclarativeStage implements StageDefinition {

    private final SpecIndex index;
    private final StageSpec spec;
    private final BranchHandler branches;
    private final DeclarativeTexts texts;

    DeclarativeStage(SpecIndex index, StageSpec spec, BranchHandler branches, DeclarativeTexts texts) {
        this.index = index;
        this.spec = spec;
        this.branches = branches;
        this.texts = texts;
    }

    @Override
    public String id() {
        return spec.getId();
    }

    @Override
    public String dialogDescription() {
        return spec.getDescription() == null || spec.getDescription().isBlank()
                ? "пользователь называет данные этапа «" + DeclarativeTexts.titleOf(spec) + "»" : spec.getDescription();
    }

    @Override
    public StepChain dialogChain() {
        return StepChain.of(DeclarativeSteps.EXTRACT_FIELDS, DeclarativeSteps.SETTLE_PENDING, DeclarativeSteps.FIELD_REPLY);
    }

    /** Все названные значения, в том числе поля будущих этапов, проверяет один и тот же шаг. */
    @Override
    public ItemChains itemChains() {
        return kind -> DeclarativeSteps.KIND_FIELD.equals(kind) ? StepChain.of(DeclarativeSteps.RESOLVE_FIELD) : StepChain.EMPTY;
    }

    @Override
    public BranchHandler branches() {
        return branches;
    }

    @Override
    public Transition nextTransition(SessionStateView state) {
        CollectedValues values = FieldStates.collected(index, state);
        if (!FieldStates.missing(index, spec, values).isEmpty()) {
            return Transition.stay();
        }
        return spec.isRequiresConfirmation() ? Transition.askConfirmation(texts.confirmation(spec, values), Scope.STAGE) : Transition.complete(Scope.STAGE);
    }

    @Override
    public ExitDecision exitCheck(SessionStateView state, Scope scope) {
        if (state.pendingQuestion().isPresent()) {
            return ExitDecision.blocked(texts.answerClarificationFirst());
        }
        List<FieldDefinition> missing = FieldStates.missing(index, spec, FieldStates.collected(index, state));
        if (!missing.isEmpty()) {
            return ExitDecision.blocked(texts.exitBlocked(missing));
        }
        if (scope == Scope.TASK && !index.isLast(spec.getId())) {
            return ExitDecision.blocked(texts.taskExitBlocked(spec));
        }
        return ExitDecision.allowed();
    }

    @Override
    public StepChain executionChain(Scope scope) {
        List<String> steps = new ArrayList<>();
        ActionDefinition action = spec.getAction();
        if (action != null) {
            action.getRequests().stream().map(ActionRequest::getName).forEach(name -> steps.add(DeclarativeSteps.requestStep(spec.getId(), name)));
            if (action.getResultTemplate() != null) {
                steps.add(DeclarativeSteps.COMPOSE_RESULT);
            }
        }
        if (scope == Scope.STAGE && !index.isLast(spec.getId())) {
            steps.add(DeclarativeSteps.ENTER_NEXT_STAGE);
        }
        return new StepChain(steps);
    }

    @Override
    public String completionText(SessionStateView state, Scope scope) {
        return texts.stageDone(spec);
    }

    @Override
    public String declinedText(SessionStateView state) {
        return texts.declined();
    }
}
