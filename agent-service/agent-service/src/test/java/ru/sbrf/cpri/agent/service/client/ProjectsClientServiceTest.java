package ru.sbrf.cpri.agent.service.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import ru.sbrf.cpri.agent.client.ProjectsClient;
import ru.sbrf.cpri.agent.client.dto.AggregationRequestDto;
import ru.sbrf.cpri.agent.client.dto.AggregationTbDto;
import ru.sbrf.cpri.agent.client.dto.ProjectInfoDto;
import ru.sbrf.cpri.agent.client.dto.ProjectInfoRequestDto;
import ru.sbrf.cpri.agent.client.dto.ProjectKeyDto;
import ru.sbrf.cpri.agent.exceptions.StepFailedException;

class ProjectsClientServiceTest {

    private final ProjectsClient client = mock(ProjectsClient.class);
    private final ProjectsClientServiceImpl service = new ProjectsClientServiceImpl(client);

    @Test
    void keysAreReturnedAsProjectServiceGaveThem() {
        List<ProjectKeyDto> keys = List.of(new ProjectKeyDto("k1", "Component_city", "Город", List.of()));
        when(client.getKeys()).thenReturn(keys);

        assertThat(service.keys()).isEqualTo(keys);
    }

    @Test
    void infoAsksForTheNamedKeysOnly() {
        List<ProjectInfoDto> projects = List.of(new ProjectInfoDto("p1", List.of()));
        when(client.info(any())).thenReturn(projects);

        List<ProjectInfoDto> result = service.info(List.of("ZTB", "Component_city"));

        ArgumentCaptor<ProjectInfoRequestDto> body = ArgumentCaptor.forClass(ProjectInfoRequestDto.class);
        verify(client).info(body.capture());
        assertThat(body.getValue().getKeys()).containsExactly("ZTB", "Component_city");
        assertThat(result).isEqualTo(projects);
    }

    @Test
    void aggregationPassesTheDateAsMillisTheTypeAndTheIdsInTheBody() {
        List<AggregationTbDto> rows = List.of(new AggregationTbDto("54", "Поволжский банк", 1, 1, null, null, null, List.of()));
        when(client.aggregationStatuses(any(), any(), any())).thenReturn(rows);

        List<AggregationTbDto> result = service.aggregationStatuses(List.of("p1", "p2"), 1782777600000L, "KASSOVO-INKASSATORSKIE");

        ArgumentCaptor<AggregationRequestDto> body = ArgumentCaptor.forClass(AggregationRequestDto.class);
        verify(client).aggregationStatuses(eq("1782777600000"), eq("KASSOVO-INKASSATORSKIE"), body.capture());
        assertThat(body.getValue().getIdList()).containsExactly("p1", "p2");
        assertThat(result).isSameAs(rows);
    }

    @Test
    void aggregationWithoutIdsSendsNoListSoProjectServiceCountsAllProjects() {
        when(client.aggregationStatuses(any(), any(), any())).thenReturn(List.of());

        service.aggregationStatuses(List.of(), 1782777600000L, "PROCHIE");

        ArgumentCaptor<AggregationRequestDto> body = ArgumentCaptor.forClass(AggregationRequestDto.class);
        verify(client).aggregationStatuses(eq("1782777600000"), eq("PROCHIE"), body.capture());
        assertThat(body.getValue().getIdList()).isNull();
    }

    @Test
    void failuresBecomeStepFailuresThatNameTheService() {
        when(client.getKeys()).thenThrow(new IllegalStateException("connection refused"));
        when(client.info(any())).thenThrow(new IllegalStateException("timeout"));
        when(client.aggregationStatuses(any(), any(), any())).thenThrow(new IllegalStateException("503"));

        assertThatThrownBy(service::keys).isInstanceOf(StepFailedException.class).hasMessageContaining("project-service").hasMessageContaining("connection refused");
        assertThatThrownBy(() -> service.info(List.of("ZTB"))).isInstanceOf(StepFailedException.class).hasMessageContaining("timeout");
        assertThatThrownBy(() -> service.aggregationStatuses(List.of("p1"), 0L, "PROCHIE")).isInstanceOf(StepFailedException.class).hasMessageContaining("503");
    }
}
