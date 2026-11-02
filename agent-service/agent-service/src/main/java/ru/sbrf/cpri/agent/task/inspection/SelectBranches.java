package ru.sbrf.cpri.agent.task.inspection;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.domain.model.OptionView;
import ru.sbrf.cpri.agent.task.spi.BranchContext;
import ru.sbrf.cpri.agent.task.spi.BranchHandler;
import ru.sbrf.cpri.agent.task.spi.BranchResult;

/** Ветви этапа выбора обследования: нет обследований или названное не найдено — ответ со списком. */
@Component
@RequiredArgsConstructor
public class SelectBranches implements BranchHandler {

    private final InspectionTexts texts;

    @Override
    public BranchResult handle(BranchContext ctx) {
        if (InspectionSteps.INSPECTION_NOT_FOUND.equals(ctx.getNegativeKind())) {
            List<String> names = ctx.getPayload().get("names") instanceof List<?> list ? list.stream().map(String::valueOf).toList() : List.of();
            return BranchResult.reply(texts.inspectionNotRecognized(names), names.stream().map(n -> new OptionView(n, n)).toList());
        }
        return BranchResult.reply(texts.noInspections());
    }
}
