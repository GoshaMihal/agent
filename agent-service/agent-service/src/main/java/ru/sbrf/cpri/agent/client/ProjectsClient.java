package ru.sbrf.cpri.agent.client;

import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import ru.sbrf.cpri.agent.client.dto.AggregationRequestDto;
import ru.sbrf.cpri.agent.client.dto.AggregationTbDto;
import ru.sbrf.cpri.agent.client.dto.ProjectInfoDto;
import ru.sbrf.cpri.agent.client.dto.ProjectInfoRequestDto;
import ru.sbrf.cpri.agent.client.dto.ProjectKeyDto;
import ru.sbrf.cpri.agent.config.MainServiceFeignConfig;

/** project-service: ключи проектов, упрощённые проекты с нужными ключами и сводка по ТБ и ГОСБ. */
@FeignClient(name = "project-service", url = "${project-service.url}", configuration = MainServiceFeignConfig.class)
public interface ProjectsClient {

    @GetMapping("/api/v1/keys")
    List<ProjectKeyDto> getKeys();

    @PostMapping("/api/v2/projects/info")
    List<ProjectInfoDto> info(@RequestBody ProjectInfoRequestDto body);

    @PostMapping("/api/v2/projects/aggregation/statuses")
    List<AggregationTbDto> aggregationStatuses(@RequestParam("reportDate") String reportDate, @RequestParam("type") String type, @RequestBody AggregationRequestDto body);
}
