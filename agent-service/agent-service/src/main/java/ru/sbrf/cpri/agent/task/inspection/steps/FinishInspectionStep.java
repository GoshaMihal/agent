package ru.sbrf.cpri.agent.task.inspection.steps;

import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.inspection.InspectionStep;
import ru.sbrf.cpri.agent.task.inspection.InspectionSteps;
import ru.sbrf.cpri.agent.task.inspection.InspectionTexts;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionState;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/** Выполнение этапа «заполнение»: итоговое сообщение. Запись шла по ходу диалога, поэтому запросов здесь нет. */
@Component
@RequiredArgsConstructor
public class FinishInspectionStep implements InspectionStep {

    private final InspectionTexts texts;

    @Override
    public String name() {
        return InspectionSteps.FINISH_INSPECTION;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        InspectionState state = new InspectionState(ctx.getState());
        return StepOutcome.ok(Map.of("reply", texts.finished(state.inspectionName(), state.savedAll().size())));
    }
}
