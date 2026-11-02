package ru.sbrf.cpri.agent.task.projectreport;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.enums.Scope;
import ru.sbrf.cpri.agent.task.projectreport.model.ProjectReportState;
import ru.sbrf.cpri.agent.task.spi.BranchHandler;
import ru.sbrf.cpri.agent.task.spi.SessionStateView;
import ru.sbrf.cpri.agent.task.spi.StageDefinition;
import ru.sbrf.cpri.agent.task.spi.StepChain;
import ru.sbrf.cpri.agent.task.spi.Transition;

/**
 * Единственный этап: параметры отчёта — дата, тип и необязательные условия по ключам проектов. На каждое сообщение они понимаются
 * заново (с учётом прежних), и когда дата и тип названы, а у каждого условия определён ключ, этап спрашивает, строить ли отчёт.
 * «Да» запускает выполнение — подбор проектов и сводку, и этап, а с ним задача, завершается; поправка или отказ возвращают к диалогу.
 */
@Component
@RequiredArgsConstructor
public class ProjectReportStage implements StageDefinition {

    private final ProjectReportBranches branches;
    private final ProjectReportTexts texts;

    @Override
    public String id() {
        return ProjectReportSteps.STAGE;
    }

    @Override
    public String dialogDescription() {
        return "пользователь называет дату и тип отчёта, значения ключей проектов (город, улица, ТБ и т. п.) или поправляет то, что агент понял";
    }

    @Override
    public StepChain dialogChain() {
        return StepChain.of(ProjectReportSteps.MAP_REPORT_PARAMS, ProjectReportSteps.MAP_CONDITIONS, ProjectReportSteps.REPORT_REPLY);
    }

    @Override
    public BranchHandler branches() {
        return branches;
    }

    /** Вопрос о продолжении задаётся, когда названы дата и тип и у каждого условия (если они есть) определён ключ. */
    @Override
    public Transition nextTransition(SessionStateView state) {
        ProjectReportState report = new ProjectReportState(state);
        return !report.reportParams().isComplete() || report.conditions().hasUnresolved() ? Transition.stay() : Transition.askConfirmation(texts.confirmQuestion(), Scope.TASK);
    }

    @Override
    public StepChain executionChain(Scope scope) {
        return StepChain.of(ProjectReportSteps.SELECT_PROJECTS, ProjectReportSteps.BUILD_REPORT);
    }

    @Override
    public String declinedText(SessionStateView state) {
        return texts.declined();
    }
}
