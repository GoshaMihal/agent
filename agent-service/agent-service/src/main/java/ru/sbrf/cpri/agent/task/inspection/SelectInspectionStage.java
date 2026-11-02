package ru.sbrf.cpri.agent.task.inspection;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionState;
import ru.sbrf.cpri.agent.enums.Scope;
import ru.sbrf.cpri.agent.task.spi.BranchHandler;
import ru.sbrf.cpri.agent.task.spi.ExitDecision;
import ru.sbrf.cpri.agent.task.spi.SessionStateView;
import ru.sbrf.cpri.agent.task.spi.StageDefinition;
import ru.sbrf.cpri.agent.task.spi.StepChain;
import ru.sbrf.cpri.agent.task.spi.Transition;

/**
 * Этап 1: выбор обследования. Завершается автоматически без подтверждения, как только обследование найдено; тогда выполняется
 * загрузка каталога и «заполнено k из N».
 */
@Component
@RequiredArgsConstructor
public class SelectInspectionStage implements StageDefinition {

    private final SelectBranches branches;
    private final InspectionTexts texts;

    @Override
    public String id() {
        return InspectionState.SELECT;
    }

    @Override
    public String dialogDescription() {
        return "пользователь называет обследование, которое хочет заполнять";
    }

    @Override
    public StepChain dialogChain() {
        return StepChain.of(InspectionSteps.SELECT_INSPECTION);
    }

    @Override
    public BranchHandler branches() {
        return branches;
    }

    @Override
    public Transition nextTransition(SessionStateView state) {
        return state.has(InspectionState.SELECT, "inspectionId") ? Transition.complete(Scope.STAGE) : Transition.stay();
    }

    /** Пока обследование не выбрано, завершать нечего. */
    @Override
    public ExitDecision exitCheck(SessionStateView state, Scope scope) {
        return state.has(InspectionState.SELECT, "inspectionId") ? ExitDecision.allowed() : ExitDecision.blocked(texts.selectFirst());
    }

    @Override
    public StepChain executionChain(Scope scope) {
        return StepChain.of(InspectionSteps.LOAD_CATALOG);
    }
}
