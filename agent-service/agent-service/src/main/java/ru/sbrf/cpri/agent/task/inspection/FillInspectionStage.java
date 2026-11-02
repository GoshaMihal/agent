package ru.sbrf.cpri.agent.task.inspection;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionState;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionBatch;
import ru.sbrf.cpri.agent.enums.Scope;
import ru.sbrf.cpri.agent.task.spi.BranchHandler;
import ru.sbrf.cpri.agent.task.spi.ItemChains;
import ru.sbrf.cpri.agent.task.spi.SessionStateView;
import ru.sbrf.cpri.agent.task.spi.StageDefinition;
import ru.sbrf.cpri.agent.task.spi.StepChain;
import ru.sbrf.cpri.agent.task.spi.Transition;

/**
 * Этап 2: заполнение. Бесконечный: запись идёт по ходу диалога (PUT в inspections-service), поэтому итогового действия нет,
 * а завершение — сообщение агента. Когда группа заполнена целиком и о ней ещё не спрашивали, этап просит подтвердить
 * завершение; выход по просьбе пользователя разрешён всегда.
 */
@Component
@RequiredArgsConstructor
public class FillInspectionStage implements StageDefinition {

    /** Уточнение по пункту: после стольких безуспешных кругов текст предлагает пропуск (см. InspectionTexts). */
    private final FillBranches branches;
    private final InspectionTexts texts;

    @Override
    public String id() {
        return InspectionState.FILL;
    }

    @Override
    public String dialogDescription() {
        return "пользователь диктует шаги обследования и их значения";
    }

    @Override
    public StepChain dialogChain() {
        return StepChain.of(InspectionSteps.STRUCTURE_SPLIT, InspectionSteps.SUMMARIZE);
    }

    @Override
    public ItemChains itemChains() {
        // Шаги у всех частей одни; для других видов элементов цепочки могли бы отличаться.
        return kind -> InspectionSteps.PART.equals(kind)
                ? StepChain.of(InspectionSteps.RESOLVE_STEP, InspectionSteps.RESOLVE_VALUE, InspectionSteps.WRITE)
                : StepChain.EMPTY;
    }

    @Override
    public BranchHandler branches() {
        return branches;
    }

    @Override
    public Transition nextTransition(SessionStateView state) {
        InspectionBatch batch = new InspectionState(state).batch();
        return batch.getCompleted().isEmpty() ? Transition.stay() : Transition.askConfirmation(texts.finishQuestion(batch.getCompleted()), Scope.TASK);
    }

    @Override
    public StepChain executionChain(Scope scope) {
        return StepChain.of(InspectionSteps.FINISH_INSPECTION);
    }

    @Override
    public String declinedText(SessionStateView state) {
        return texts.continuing();
    }
}
