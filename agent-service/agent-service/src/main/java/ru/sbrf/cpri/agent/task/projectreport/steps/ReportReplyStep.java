package ru.sbrf.cpri.agent.task.projectreport.steps;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.projectreport.ProjectReportStep;
import ru.sbrf.cpri.agent.task.projectreport.ProjectReportSteps;
import ru.sbrf.cpri.agent.task.projectreport.ProjectReportTexts;
import ru.sbrf.cpri.agent.task.projectreport.model.Conditions;
import ru.sbrf.cpri.agent.task.projectreport.model.ConditionsChange;
import ru.sbrf.cpri.agent.task.projectreport.model.ProjectReportState;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportParams;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/**
 * Единственный ответ диалога: собирает из того, что поняли шаги условий и параметров, и из состояния сессии одно сообщение —
 * условия, дата, тип и чего ещё не хватает. Вопрос «строить отчёт?» к нему добавляет этап, когда всё названо. Ничего не меняет.
 */
@Component
@RequiredArgsConstructor
public class ReportReplyStep implements ProjectReportStep {

    private final ProjectReportTexts texts;

    @Override
    public String name() {
        return ProjectReportSteps.REPORT_REPLY;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        ProjectReportState state = new ProjectReportState(ctx.getState());
        Conditions conditions = state.conditions();
        ReportParams params = state.reportParams();
        ConditionsChange change = ConditionsChange.of(ctx.getResults().data(ProjectReportSteps.MAP_CONDITIONS, -1));
        Map<String, Object> named = ctx.getResults().data(ProjectReportSteps.MAP_REPORT_PARAMS, -1);
        String unclearDate = text(named.get(MapReportParamsStep.UNCLEAR_DATE));
        String unclearType = text(named.get(MapReportParamsStep.UNCLEAR_TYPE));
        boolean paramsTouched = Boolean.TRUE.equals(named.get(MapReportParamsStep.DATE_CHANGED)) || Boolean.TRUE.equals(named.get(MapReportParamsStep.TYPE_CHANGED))
                || unclearDate != null || unclearType != null;

        List<String> lines = new ArrayList<>();
        if (change == ConditionsChange.NO_KEYS) {
            lines.add(texts.noKeys());
        }
        if (change == ConditionsChange.CLEARED) {
            lines.add(texts.allRemoved());
        }
        boolean nothingNew = change == ConditionsChange.UNCHANGED && !paramsTouched && (!conditions.isEmpty() || params.hasDate() || params.hasType());
        if (nothingNew) {
            lines.add(texts.nothingNew(conditions, params));
        } else {
            addKnown(lines, conditions, params);
        }
        if (!params.isComplete()) {
            lines.add(texts.askForParams(!params.hasDate(), !params.hasType(), conditions.isEmpty(), unclearDate, unclearType));
        } else if (conditions.isEmpty()) {
            lines.add(texts.noConditionsNote());
        }
        return StepOutcome.ok(Map.of("reply", String.join("\n", lines)));
    }

    private void addKnown(List<String> lines, Conditions conditions, ReportParams params) {
        if (!conditions.isEmpty()) {
            lines.add(texts.understood(conditions));
        }
        if (params.hasDate()) {
            lines.add(texts.reportDate(params.getReportDate()));
        }
        if (params.hasType()) {
            lines.add(texts.reportType(params.getType()));
        }
    }

    private static String text(Object value) {
        return value == null ? null : value.toString();
    }
}
