package ru.sbrf.cpri.agent.task.projectreport;

import static org.assertj.core.api.Assertions.assertThat;
import static ru.sbrf.cpri.agent.support.FakeProjects.CITY;
import static ru.sbrf.cpri.agent.support.ProjectReportFixtures.REPORT_DATE;
import static ru.sbrf.cpri.agent.support.ProjectReportFixtures.ctx;
import static ru.sbrf.cpri.agent.support.ProjectReportFixtures.view;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.enums.Scope;
import ru.sbrf.cpri.agent.support.FakeLlm;
import ru.sbrf.cpri.agent.support.FakeProjects;
import ru.sbrf.cpri.agent.task.TaskRegistry;
import ru.sbrf.cpri.agent.task.projectreport.llm.ConditionsParser;
import ru.sbrf.cpri.agent.task.projectreport.llm.KeyValueMatcher;
import ru.sbrf.cpri.agent.task.projectreport.llm.ReportParamsParser;
import ru.sbrf.cpri.agent.task.projectreport.model.Conditions;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportParams;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportType;
import ru.sbrf.cpri.agent.task.projectreport.model.Term;
import ru.sbrf.cpri.agent.task.projectreport.steps.BuildReportStep;
import ru.sbrf.cpri.agent.task.projectreport.steps.MapConditionsStep;
import ru.sbrf.cpri.agent.task.projectreport.steps.MapReportParamsStep;
import ru.sbrf.cpri.agent.task.projectreport.steps.ReportReplyStep;
import ru.sbrf.cpri.agent.task.projectreport.steps.SelectProjectsStep;
import ru.sbrf.cpri.agent.task.spi.AskConfirmationTransition;
import ru.sbrf.cpri.agent.task.spi.BranchContext;
import ru.sbrf.cpri.agent.task.spi.ReplyBranchResult;
import ru.sbrf.cpri.agent.task.spi.StepFunction;
import ru.sbrf.cpri.agent.task.spi.StepResults;
import ru.sbrf.cpri.agent.task.spi.StayTransition;

/** Описание задачи: этап, цепочки, переходы и ветви негативных исходов. */
class ProjectReportTaskTest {

    private final ProjectReportTexts texts = new ProjectReportTexts();
    private final ProjectReportStage stage = new ProjectReportStage(new ProjectReportBranches(texts), texts);
    private final FakeLlm llm = new FakeLlm();
    private final FakeProjects projects = new FakeProjects();
    private final ProjectReportTask task = new ProjectReportTask(stage, List.of(new MapConditionsStep(projects, new ConditionsParser(llm)),
            new MapReportParamsStep(new ReportParamsParser(llm, Clock.fixed(Instant.parse("2026-11-01T09:00:00Z"), ZoneOffset.UTC))), new ReportReplyStep(texts),
            new SelectProjectsStep(projects, new KeyValueMatcher(llm)), new BuildReportStep(projects)));

    private static final Term SAMARA = new Term(CITY, "Город", "Самара", false);
    private static final ReportParams PEREFORMAT_ON_JUNE_30 = new ReportParams(REPORT_DATE, ReportType.PEREFORMAT);

    @Test
    void taskHasOneStageAndAllItsChainStepsAreDescribedSoTheRegistryAcceptsIt() {
        TaskRegistry registry = new TaskRegistry(List.of(task));

        assertThat(registry.require("PROJECT_REPORT")).isSameAs(task);
        assertThat(task.title()).isEqualTo("Отчёт по проектам");
        assertThat(task.serviceId()).isEqualTo("project-service");
        assertThat(task.stages()).containsExactly(stage);
        assertThat(task.steps()).extracting(StepFunction::name).containsExactlyInAnyOrder("map_conditions", "map_report_params", "report_reply", "select_projects", "build_report");
        assertThat(task.description()).contains("отчёт по проектам").contains("дату отчёта").contains("тип").doesNotContain("обследован");
    }

    @Test
    void theTaskIsCompletedOnlyByConfirmation() {
        assertThat(task.finishIntents()).isEmpty();
        assertThat(task.questions()).isEmpty();
        assertThat(stage.completesTask(Scope.TASK, true)).isTrue();
    }

    @Test
    void stageChainsFollowTheScenario() {
        assertThat(stage.id()).isEqualTo("conditions");
        assertThat(stage.dialogChain().getSteps()).containsExactly("map_report_params", "map_conditions", "report_reply");
        assertThat(stage.executionChain(Scope.TASK).getSteps()).containsExactly("select_projects", "build_report");
        assertThat(stage.dialogDescription()).contains("дату и тип отчёта").contains("значения ключей");
        assertThat(stage.declinedText(view(Conditions.empty()))).isEqualTo(texts.declined());
    }

    @Test
    void dateAndTypeAreFollowedByAQuestionAboutContinuingWithOrWithoutConditions() {
        for (Conditions conditions : List.of(Conditions.empty(), new Conditions(List.of(SAMARA)))) {
            var transition = stage.nextTransition(view(conditions, PEREFORMAT_ON_JUNE_30));

            assertThat(transition).isInstanceOf(AskConfirmationTransition.class);
            assertThat(((AskConfirmationTransition) transition).getText()).isEqualTo(texts.confirmQuestion());
            assertThat(((AskConfirmationTransition) transition).getScope()).isEqualTo(Scope.TASK);
        }
    }

    @Test
    void withoutTheDateOrTheTypeOrWithAnUnresolvedKeyTheStageStaysAndDoesNotAsk() {
        assertThat(stage.nextTransition(view(new Conditions(List.of(SAMARA))))).as("ничего из параметров").isInstanceOf(StayTransition.class);
        assertThat(stage.nextTransition(view(Conditions.empty(), new ReportParams(REPORT_DATE, null)))).as("нет типа").isInstanceOf(StayTransition.class);
        assertThat(stage.nextTransition(view(Conditions.empty(), new ReportParams(null, ReportType.PROCHIE)))).as("нет даты").isInstanceOf(StayTransition.class);
        assertThat(stage.nextTransition(view(new Conditions(List.of(SAMARA, new Term(null, null, "54", false))), PEREFORMAT_ON_JUNE_30)))
                .as("ключ не определён").isInstanceOf(StayTransition.class);
    }

    @Test
    void notFoundBranchAnswersWithTheValuesNobodyHas() {
        BranchContext branch = new BranchContext(ctx("да", view(new Conditions(List.of(SAMARA))), StepResults.empty()), "select_projects",
                ProjectReportSteps.PROJECTS_NOT_FOUND, Map.of("missing", List.of("Город = Самара")), -1, 0);

        var result = (ReplyBranchResult) stage.branches().handle(branch);

        assertThat(result.getText()).isEqualTo(texts.projectsNotFound(List.of("Город = Самара")));
        assertThat(((ReplyBranchResult) stage.branches().handle(new BranchContext(branch.getStep(), "build_report", ProjectReportSteps.PROJECTS_NOT_FOUND, Map.of(), -1, 0)))
                .getText()).isEqualTo(texts.projectsNotFound(List.of()));
    }

    @Test
    void emptySummaryBranchSaysThereAreNoExecutionProjectsForTheseParameters() {
        BranchContext branch = new BranchContext(ctx("да", view(new Conditions(List.of(SAMARA)), PEREFORMAT_ON_JUNE_30), StepResults.empty()), "build_report",
                ProjectReportSteps.REPORT_EMPTY, Map.of(), -1, 0);

        assertThat(((ReplyBranchResult) stage.branches().handle(branch)).getText()).isEqualTo(texts.reportEmpty())
                .isEqualTo("По этим параметрам проектов группы «Исполнение» не нашлось. Поправьте условия, дату отчёта или тип.");
    }
}
