package ru.sbrf.cpri.agent.task.inspection.steps;

import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.inspection.InspectionStep;
import ru.sbrf.cpri.agent.task.inspection.InspectionSteps;
import ru.sbrf.cpri.agent.task.inspection.llm.MessageStructurer;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionState;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionBatch;
import ru.sbrf.cpri.agent.task.inspection.model.Part;
import ru.sbrf.cpri.agent.task.spi.LoopItem;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/** Шаг-разбиение: реплика превращается в части «шаг + значение», каждая часть — элемент цикла. Начинает новый пакет итога. */
@Component
@RequiredArgsConstructor
public class StructureSplitStep implements InspectionStep {

    private final MessageStructurer structurer;

    @Override
    public String name() {
        return InspectionSteps.STRUCTURE_SPLIT;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        List<Part> parts = structurer.structure(ctx.getText(), new InspectionState(ctx.getState()).catalog());
        if (parts.isEmpty()) {
            return StepOutcome.negative(InspectionSteps.NOTHING_RECOGNIZED);
        }
        List<LoopItem> items = parts.stream().map(p -> new LoopItem(InspectionSteps.PART, p.toPayload())).toList();
        return StepOutcome.split(items, Map.of(), Map.of("batch", InspectionBatch.empty()));
    }
}
