package ru.sbrf.cpri.agent.task.inspection;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.inspection.model.AnswerType;
import ru.sbrf.cpri.agent.task.inspection.model.Catalog;
import ru.sbrf.cpri.agent.task.inspection.model.Group;
import ru.sbrf.cpri.agent.task.inspection.model.Step;
import ru.sbrf.cpri.agent.client.dto.InspectionGroupDto;
import ru.sbrf.cpri.agent.client.dto.InspectionStepDto;
import ru.sbrf.cpri.agent.service.client.InspectionsClientService;

/** Загружает группы и шаги сценария из inspections-service. */
@Component
@RequiredArgsConstructor
public class CatalogLoader {

    private static final String OPTION_PREFIX = "answerValue";

    private final InspectionsClientService client;

    public Catalog load(String scenarioId) {
        List<Group> groups = new ArrayList<>();
        for (InspectionGroupDto group : client.groups(scenarioId)) {
            List<InspectionStepDto> steps = client.steps(scenarioId, group.getId());
            if (steps.isEmpty()) {
                continue;
            }
            groups.add(new Group(group.getId(), group.getName(), steps.stream().map(step -> toStep(group, step)).toList()));
        }
        return new Catalog(groups);
    }

    private static Step toStep(InspectionGroupDto group, InspectionStepDto step) {
        Map<String, String> property = step.getProperty() == null ? Map.of() : step.getProperty();
        List<String> options = property.entrySet().stream().filter(e -> e.getKey().startsWith(OPTION_PREFIX))
                .sorted(Comparator.comparingInt(e -> Integer.parseInt(e.getKey().substring(OPTION_PREFIX.length()))))
                .map(Map.Entry::getValue).toList();
        return new Step(step.getId(), group.getId(), group.getName(), step.getQuestion().trim(),
                AnswerType.of(property.get("answerType"), options), property.get("unit"), options);
    }
}
