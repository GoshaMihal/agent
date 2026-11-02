package ru.sbrf.cpri.agent.task.projectreport;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.spi.BranchContext;
import ru.sbrf.cpri.agent.task.spi.BranchHandler;
import ru.sbrf.cpri.agent.task.spi.BranchResult;

/**
 * Ветви этапа: проекты по условиям не нашлись или сводка за дату пуста. Движок возвращает этап в ACTIVE, параметры остаются, и
 * пользователь может их поправить; новых вопросов ветвь не задаёт.
 */
@Component
@RequiredArgsConstructor
public class ProjectReportBranches implements BranchHandler {

    private final ProjectReportTexts texts;

    @Override
    public BranchResult handle(BranchContext ctx) {
        if (ProjectReportSteps.REPORT_EMPTY.equals(ctx.getNegativeKind())) {
            return BranchResult.reply(texts.reportEmpty());
        }
        List<String> missing = ctx.getPayload().get("missing") instanceof List<?> list ? list.stream().map(String::valueOf).toList() : List.of();
        return BranchResult.reply(texts.projectsNotFound(missing));
    }
}
