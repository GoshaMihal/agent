package ru.sbrf.cpri.agent.task.projectreport;

import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.enums.Scope;
import ru.sbrf.cpri.agent.task.spi.StageDefinition;
import ru.sbrf.cpri.agent.task.spi.StepFunction;
import ru.sbrf.cpri.agent.task.spi.TaskDefinition;

/**
 * Задача «Отчёт по проектам» (PROJECT_REPORT): пользователь называет дату и тип отчёта и, если нужно, значения ключей проектов;
 * агент сопоставляет значения с ключами project-service, после подтверждения находит подходящие проекты и присылает таблицу сводки
 * по ТБ и ГОСБ. Один этап. Завершить задачу можно только подтверждением: просьба «завершить» запустила бы отчёт, не показав понятые
 * параметры.
 */
@Component
public class ProjectReportTask implements TaskDefinition {

    public static final String ID = "PROJECT_REPORT";

    private final List<StageDefinition> stages;
    private final List<StepFunction> steps;

    public ProjectReportTask(ProjectReportStage stage, List<ProjectReportStep> steps) {
        this.stages = List.of(stage);
        this.steps = List.copyOf(steps);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String title() {
        return "Отчёт по проектам";
    }

    @Override
    public String description() {
        return "сводный отчёт по проектам: пользователь называет дату отчёта и тип (переформатирование, кассово-инкассаторские центры, реновация, "
                + "прочие) и при желании значения ключей проектов (ТБ, ГОСБ, город, улица и т. п.), а агент присылает таблицу по ТБ и ГОСБ — "
                + "плановые, сданные, в работе и прогноз";
    }

    @Override
    public String serviceId() {
        return "project-service";
    }

    @Override
    public List<StageDefinition> stages() {
        return stages;
    }

    @Override
    public List<StepFunction> steps() {
        return steps;
    }

    @Override
    public Set<Scope> finishIntents() {
        return Set.of();
    }
}
