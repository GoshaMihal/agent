package ru.sbrf.cpri.agent.service.client;

import java.util.List;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.sbrf.cpri.agent.client.ProjectsClient;
import ru.sbrf.cpri.agent.client.dto.AggregationRequestDto;
import ru.sbrf.cpri.agent.client.dto.AggregationTbDto;
import ru.sbrf.cpri.agent.client.dto.ProjectInfoDto;
import ru.sbrf.cpri.agent.client.dto.ProjectInfoRequestDto;
import ru.sbrf.cpri.agent.client.dto.ProjectKeyDto;
import ru.sbrf.cpri.agent.exceptions.StepFailedException;

@Service
@RequiredArgsConstructor
public class ProjectsClientServiceImpl implements ProjectsClientService {

    private final ProjectsClient client;

    @Override
    public List<ProjectKeyDto> keys() {
        return call("список ключей", client::getKeys);
    }

    @Override
    public List<ProjectInfoDto> info(List<String> keyNames) {
        return call("проекты с ключами", () -> client.info(new ProjectInfoRequestDto(keyNames)));
    }

    @Override
    public List<AggregationTbDto> aggregationStatuses(List<String> projectIds, long reportDateMillis, String type) {
        AggregationRequestDto body = new AggregationRequestDto(projectIds.isEmpty() ? null : projectIds);
        return call("сводка по ТБ и ГОСБ", () -> client.aggregationStatuses(String.valueOf(reportDateMillis), type, body));
    }

    private static <T> T call(String what, Supplier<T> request) {
        try {
            return request.get();
        } catch (RuntimeException e) {
            throw new StepFailedException("project-service: " + what + ": " + e.getMessage(), e);
        }
    }
}
