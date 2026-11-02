package ru.sbrf.cpri.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.stream.binder.test.TestChannelBinderConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import ru.sbrf.cpri.agent.support.TestAgentConfig;
import ru.sbrf.cpri.agent.task.TaskRegistry;
import ru.sbrf.cpri.agent.task.inspection.InspectionTask;

@SpringBootTest
@ActiveProfiles("test")
@Import({TestChannelBinderConfiguration.class, TestAgentConfig.class})
class AgentServiceContextTest {

    @Autowired
    TaskRegistry registry;

    @Test
    void registersInspectionTaskWithTwoStages() {
        assertThat(registry.find(InspectionTask.ID)).isPresent();
        assertThat(registry.require(InspectionTask.ID).stages()).extracting("class.simpleName")
                .containsExactly("SelectInspectionStage", "FillInspectionStage");
    }
}
