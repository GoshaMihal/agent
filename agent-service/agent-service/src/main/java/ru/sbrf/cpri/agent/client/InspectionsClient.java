package ru.sbrf.cpri.agent.client;

import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import ru.sbrf.cpri.agent.client.dto.InspectionAnswerDto;
import ru.sbrf.cpri.agent.client.dto.InspectionAnswerUpdateRequestDto;
import ru.sbrf.cpri.agent.client.dto.InspectionGroupDto;
import ru.sbrf.cpri.agent.client.dto.InspectionStepDto;
import ru.sbrf.cpri.agent.client.dto.InspectionSummaryDto;
import ru.sbrf.cpri.agent.config.MainServiceFeignConfig;

/** inspections-service: список обследований, каталог шагов и запись ответов. */
@FeignClient(name = "inspections-service", url = "${inspections-service.url}", configuration = MainServiceFeignConfig.class)
public interface InspectionsClient {

    @GetMapping("/api/v2/inspections")
    List<InspectionSummaryDto> getInspections();

    @GetMapping("/api/v2/scenarios/{scenarioId}/groups")
    List<InspectionGroupDto> getGroups(@PathVariable("scenarioId") String scenarioId);

    @GetMapping("/api/v2/scenarios/{scenarioId}/groups/{groupId}/steps")
    List<InspectionStepDto> getSteps(@PathVariable("scenarioId") String scenarioId, @PathVariable("groupId") String groupId);

    @PutMapping("/api/v2/inspections/{inspectionId}/steps/{stepId}")
    InspectionAnswerDto putStepAnswer(@PathVariable("inspectionId") String inspectionId, @PathVariable("stepId") String stepId,
            @RequestHeader("Idempotency-Key") String idempotencyKey, @RequestBody InspectionAnswerUpdateRequestDto body);

    @GetMapping("/api/v2/inspections/{inspectionId}/answers")
    List<InspectionAnswerDto> getAnswers(@PathVariable("inspectionId") String inspectionId);
}
