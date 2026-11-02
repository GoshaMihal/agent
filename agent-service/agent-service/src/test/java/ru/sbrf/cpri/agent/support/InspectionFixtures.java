package ru.sbrf.cpri.agent.support;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import ru.sbrf.cpri.agent.task.inspection.CatalogLoader;
import ru.sbrf.cpri.agent.task.inspection.model.Catalog;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionState;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionBatch;
import ru.sbrf.cpri.agent.domain.model.PendingQuestion;
import ru.sbrf.cpri.agent.enums.StageState;
import ru.sbrf.cpri.agent.task.spi.SessionStateView;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;
import ru.sbrf.cpri.agent.task.spi.StepResultEntry;
import ru.sbrf.cpri.agent.task.spi.StepResults;

/** Каталог и состояние обследования для модульных тестов шагов. */
public final class InspectionFixtures {

    public static final FakeInspections BACKEND = new FakeInspections();

    private InspectionFixtures() {
    }

    /** Каталог из FakeInspections: S1 толщина (число), S2 покрытие (выбор), S3 комментарий (текст), S4 покрытие козырька (выбор). */
    public static Catalog catalog() {
        return new CatalogLoader(BACKEND).load(FakeInspections.SCENARIO_ID);
    }

    public static Map<String, Object> selectData(Catalog catalog) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("inspectionId", FakeInspections.INSPECTION_ID);
        data.put("inspectionName", "Крыльцо");
        data.put("scenarioId", FakeInspections.SCENARIO_ID);
        data.put("catalog", catalog.toState());
        return data;
    }

    public static Map<String, Object> fillData(Map<String, String> filled, InspectionBatch batch, List<String> announced, Map<String, String> savedAll) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("filled", new LinkedHashMap<>(filled));
        data.put("batch", batch.toState());
        data.put("announced", announced);
        data.put("savedAll", new LinkedHashMap<>(savedAll));
        return data;
    }

    public static SessionStateView view(Map<String, String> filled, InspectionBatch batch, PendingQuestion pending) {
        Map<String, Map<String, Object>> data = new LinkedHashMap<>();
        data.put(InspectionState.SELECT, selectData(catalog()));
        data.put(InspectionState.FILL, fillData(filled, batch, List.of(), Map.of()));
        return new SessionStateView(InspectionState.FILL, StageState.ACTIVE, data, pending);
    }

    public static SessionStateView view(Map<String, String> filled) {
        return view(filled, new InspectionBatch(Map.of(), List.of(), List.of(), List.of()), null);
    }

    public static StepContext ctx(String text, SessionStateView state, Map<String, Object> item, int itemIndex, StepResults results) {
        return new StepContext(UUID.randomUUID(), UUID.randomUUID(), "u", "FILL_INSPECTION", InspectionState.FILL, StageState.ACTIVE, 0,
                itemIndex, 1, "key-1", text, state, results, item);
    }

    public static StepContext ctx(String text, SessionStateView state) {
        return ctx(text, state, null, -1, StepResults.empty());
    }

    public static StepResults resultsOf(Object... namesIndexesAndData) {
        List<StepResultEntry> entries = new java.util.ArrayList<>();
        for (int i = 0; i < namesIndexesAndData.length; i += 3) {
            @SuppressWarnings("unchecked")
            Map<String, Object> data = (Map<String, Object>) namesIndexesAndData[i + 2];
            entries.add(new StepResultEntry((String) namesIndexesAndData[i], (Integer) namesIndexesAndData[i + 1], StepOutcome.ok(data)));
        }
        return new StepResults(entries);
    }
}
