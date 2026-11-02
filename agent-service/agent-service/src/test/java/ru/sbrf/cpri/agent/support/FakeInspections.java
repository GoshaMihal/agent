package ru.sbrf.cpri.agent.support;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import ru.sbrf.cpri.agent.client.dto.InspectionAnswerDto;
import ru.sbrf.cpri.agent.client.dto.InspectionGroupDto;
import ru.sbrf.cpri.agent.client.dto.InspectionStepDto;
import ru.sbrf.cpri.agent.client.dto.InspectionSummaryDto;
import ru.sbrf.cpri.agent.exceptions.StepFailedException;
import ru.sbrf.cpri.agent.service.client.InspectionsClientService;

/** inspections-service в памяти: один сценарий с двумя группами и счётчиком запросов записи. */
public class FakeInspections implements InspectionsClientService {

    public static final String INSPECTION_ID = "insp-1";
    public static final String SCENARIO_ID = "sc-1";

    public static final String BASE_THICKNESS = "st-1";
    public static final String COATING = "st-2";
    public static final String COMMENT = "st-3";
    public static final String CANOPY_COATING = "st-4";

    private final Map<String, String> answers = new LinkedHashMap<>();
    private final List<String> putLog = new ArrayList<>();
    private final AtomicInteger putFailures = new AtomicInteger();
    private volatile List<InspectionSummaryDto> inspections = defaultInspections();

    public static List<InspectionSummaryDto> defaultInspections() {
        return List.of(new InspectionSummaryDto(INSPECTION_ID, "Крыльцо", "2026-01-01T00:00:00Z", "Обследование крыльца", SCENARIO_ID));
    }

    public synchronized void reset() {
        answers.clear();
        putLog.clear();
        putFailures.set(0);
        inspections = defaultInspections();
    }

    public void setInspections(List<InspectionSummaryDto> list) {
        this.inspections = list;
    }

    /** Первые {@code count} запросов записи падают, как при недоступном сервисе. */
    public void failNextPuts(int count) {
        putFailures.set(count);
    }

    public synchronized Map<String, String> answers() {
        return new LinkedHashMap<>(answers);
    }

    public synchronized void preset(String stepId, String value) {
        answers.put(stepId, value);
    }

    public synchronized List<String> putLog() {
        return List.copyOf(putLog);
    }

    @Override
    public List<InspectionSummaryDto> inspections() {
        return inspections;
    }

    @Override
    public List<InspectionGroupDto> groups(String scenarioId) {
        return List.of(new InspectionGroupDto("g-1", "Крыльцо", 1), new InspectionGroupDto("g-2", "Козырёк", 2));
    }

    @Override
    public List<InspectionStepDto> steps(String scenarioId, String groupId) {
        if ("g-1".equals(groupId)) {
            return List.of(
                    new InspectionStepDto(BASE_THICKNESS, "Укажите толщину основания", 1, Map.of("answerType", "number", "unit", "мм")),
                    new InspectionStepDto(COATING, "Тип покрытия", 2, Map.of("answerType", "select", "answerValue1", "Плитка", "answerValue2", "Бетон")),
                    new InspectionStepDto(COMMENT, "Комментарий", 3, Map.of("answerType", "text")));
        }
        return List.of(new InspectionStepDto(CANOPY_COATING, "Тип покрытия козырька", 1,
                Map.of("answerType", "select", "answerValue1", "Металлочерепица", "answerValue2", "Профнастил")));
    }

    @Override
    public synchronized List<InspectionAnswerDto> answers(String inspectionId) {
        List<InspectionAnswerDto> list = new ArrayList<>();
        answers.forEach((stepId, value) -> list.add(new InspectionAnswerDto("a-" + stepId, "2026-01-01T00:00:00Z", value, "q", stepId)));
        return list;
    }

    @Override
    public synchronized InspectionAnswerDto putAnswer(String inspectionId, String stepId, String value, String idempotencyKey) {
        if (putFailures.getAndUpdate(n -> Math.max(0, n - 1)) > 0) {
            throw new StepFailedException("inspections-service недоступен");
        }
        answers.put(stepId, value);
        putLog.add(stepId + "=" + value + " [" + idempotencyKey + "]");
        return new InspectionAnswerDto("a-" + stepId, "2026-01-01T00:00:00Z", value, "q", stepId);
    }
}
