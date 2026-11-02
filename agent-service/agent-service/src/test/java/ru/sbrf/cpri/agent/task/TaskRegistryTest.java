package ru.sbrf.cpri.agent.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.support.DemoTaskConfig;
import ru.sbrf.cpri.agent.task.spi.StageDefinition;
import ru.sbrf.cpri.agent.task.spi.StepChain;
import ru.sbrf.cpri.agent.task.spi.TaskDefinition;

class TaskRegistryTest {

    private final TaskDefinition demo = new DemoTaskConfig().demoTask();

    @Test
    void registryFindsTasksStagesAndFunctions() {
        TaskRegistry registry = new TaskRegistry(List.of(demo));

        assertThat(registry.all()).containsExactly(demo);
        assertThat(registry.find("DEMO")).containsSame(demo);
        assertThat(registry.find("NOPE")).isEmpty();
        assertThat(registry.firstStage(demo).id()).isEqualTo("collect");
        assertThat(registry.nextStage(demo, "collect")).map(StageDefinition::id).contains("done");
        assertThat(registry.nextStage(demo, "done")).isEmpty();
        assertThat(registry.function(demo, "apply")).isPresent();
        assertThat(registry.function(demo, "nope")).isEqualTo(Optional.empty());
        assertThat(registry.stage(demo, "done").id()).isEqualTo("done");
    }

    @Test
    void unknownTaskOrStageIsAnError() {
        TaskRegistry registry = new TaskRegistry(List.of(demo));

        assertThatThrownBy(() -> registry.require("NOPE")).isInstanceOf(IllegalStateException.class).hasMessageContaining("NOPE");
        assertThatThrownBy(() -> registry.stage(demo, "nowhere")).isInstanceOf(IllegalStateException.class).hasMessageContaining("nowhere");
    }

    @Test
    void duplicateTaskIdsAreRejectedAtStartup() {
        assertThatThrownBy(() -> new TaskRegistry(List.of(demo, demo))).isInstanceOf(IllegalStateException.class).hasMessageContaining("дважды");
    }

    @Test
    void chainWithUnknownStepIsRejectedAtStartup() {
        TaskDefinition broken = new TaskDefinition() {
            @Override
            public String id() {
                return "BROKEN";
            }

            @Override
            public String title() {
                return "t";
            }

            @Override
            public String description() {
                return "d";
            }

            @Override
            public String serviceId() {
                return "s";
            }

            @Override
            public List<StageDefinition> stages() {
                return List.of(new DemoTaskConfig().demoTask().stages().get(0));
            }

            @Override
            public List<ru.sbrf.cpri.agent.task.spi.StepFunction> steps() {
                return List.of();
            }
        };

        assertThatThrownBy(() -> new TaskRegistry(List.of(broken))).isInstanceOf(IllegalStateException.class).hasMessageContaining("collect_value");
        assertThat(StepChain.of("a", "b").getSteps()).containsExactly("a", "b");
    }

    @Test
    void taskWithoutStagesIsRejected() {
        TaskDefinition empty = new TaskDefinition() {
            @Override
            public String id() {
                return "EMPTY";
            }

            @Override
            public String title() {
                return "t";
            }

            @Override
            public String description() {
                return "d";
            }

            @Override
            public String serviceId() {
                return "s";
            }

            @Override
            public List<StageDefinition> stages() {
                return List.of();
            }

            @Override
            public List<ru.sbrf.cpri.agent.task.spi.StepFunction> steps() {
                return List.of();
            }
        };

        assertThatThrownBy(() -> new TaskRegistry(List.of(empty))).isInstanceOf(IllegalStateException.class).hasMessageContaining("нет этапов");
    }
}
