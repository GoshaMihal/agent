package ru.sbrf.cpri.agent.task.projectreport.steps;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.client.dto.ProjectKeyDto;
import ru.sbrf.cpri.agent.service.client.ProjectsClientService;
import ru.sbrf.cpri.agent.task.projectreport.ProjectReportStep;
import ru.sbrf.cpri.agent.task.projectreport.ProjectReportSteps;
import ru.sbrf.cpri.agent.task.projectreport.llm.ConditionsParser;
import ru.sbrf.cpri.agent.task.projectreport.model.Conditions;
import ru.sbrf.cpri.agent.task.projectreport.model.ConditionsChange;
import ru.sbrf.cpri.agent.task.projectreport.model.ProjectReportState;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/**
 * Сообщение пользователя → условия отчёта: значения относятся к ключам project-service, подходит проект с любым из них. Идёт после
 * {@code map_report_params}: тип и дата, уже взятые из сообщения, не должны стать условиями. Шаг только сохраняет понятое и сообщает, что изменилось; ответ пользователю собирает {@code report_reply}. Сообщение-поправка меняет
 * только то, о чём оно: остальные условия остаются. Только чтение.
 */
@Component
@RequiredArgsConstructor
public class MapConditionsStep implements ProjectReportStep {

    private final ProjectsClientService projects;
    private final ConditionsParser parser;

    @Override
    public String name() {
        return ProjectReportSteps.MAP_CONDITIONS;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        List<ProjectKeyDto> keys = projects.keys();
        if (keys.isEmpty()) {
            return result(ConditionsChange.NO_KEYS, Map.of());
        }
        ProjectReportState state = new ProjectReportState(ctx.getState());
        Conditions previous = state.conditions();
        Conditions understood = parser.parse(ctx.getText(), keys, previous, state.reportParams());
        if (understood.equals(previous)) {
            return result(ConditionsChange.UNCHANGED, Map.of());
        }
        if (understood.isEmpty()) {
            Map<String, Object> cleared = new HashMap<>();
            cleared.put(ProjectReportState.CONDITIONS, null);
            return result(ConditionsChange.CLEARED, cleared);
        }
        return result(ConditionsChange.CHANGED, Map.of(ProjectReportState.CONDITIONS, understood.toState()));
    }

    private static StepOutcome result(ConditionsChange change, Map<String, Object> patch) {
        return StepOutcome.ok(Map.of(ConditionsChange.DATA_KEY, change.name()), patch);
    }
}
