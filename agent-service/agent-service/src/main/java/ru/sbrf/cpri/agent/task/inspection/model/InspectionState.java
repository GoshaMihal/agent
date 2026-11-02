package ru.sbrf.cpri.agent.task.inspection.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ru.sbrf.cpri.agent.task.spi.SessionStateView;

/**
 * Состояние задачи обследования. Этап «select_inspection»: выбранное обследование и каталог. Этап «fill»: заполненные шаги,
 * объявленные группы, всё записанное за сессию и пакет текущей реплики (записано, пропущено, заметки, завершённые группы).
 */
public final class InspectionState {

    public static final String SELECT = "select_inspection";
    public static final String FILL = "fill";

    private final SessionStateView view;

    public InspectionState(SessionStateView view) {
        this.view = view;
    }

    public String inspectionId() {
        return view.string(SELECT, "inspectionId");
    }

    public String inspectionName() {
        return view.string(SELECT, "inspectionName");
    }

    public Catalog catalog() {
        return Catalog.fromState(view.get(SELECT, "catalog"));
    }

    /** Заполненные шаги: id шага → значение. */
    public Map<String, String> filled() {
        return strings(view.map(FILL, "filled"));
    }

    /** Всё, что записано за сессию: id шага → значение. */
    public Map<String, String> savedAll() {
        return strings(view.map(FILL, "savedAll"));
    }

    public List<String> announced() {
        return strings(view.list(FILL, "announced"));
    }

    public InspectionBatch batch() {
        Map<String, Object> raw = view.map(FILL, "batch");
        return new InspectionBatch(strings(raw.get("saved") instanceof Map<?, ?> m ? m : Map.of()), strings(raw.get("skipped") instanceof List<?> l ? l : List.of()),
                strings(raw.get("notices") instanceof List<?> l ? l : List.of()), strings(raw.get("completed") instanceof List<?> l ? l : List.of()));
    }

    private static Map<String, String> strings(Map<?, ?> source) {
        Map<String, String> result = new LinkedHashMap<>();
        source.forEach((k, v) -> result.put(String.valueOf(k), String.valueOf(v)));
        return result;
    }

    private static List<String> strings(List<?> source) {
        return new ArrayList<>(source.stream().map(String::valueOf).toList());
    }
}
