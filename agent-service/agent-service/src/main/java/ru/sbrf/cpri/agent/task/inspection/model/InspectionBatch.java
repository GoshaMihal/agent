package ru.sbrf.cpri.agent.task.inspection.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Value;

/** Пакет одной реплики пользователя (с возможными уточнениями): итог собирается из него. */
@Value
public class InspectionBatch {

    Map<String, String> saved;
    List<String> skipped;
    List<String> notices;
    List<String> completed;

    public static Map<String, Object> empty() {
        Map<String, Object> batch = new LinkedHashMap<>();
        batch.put("saved", new LinkedHashMap<String, String>());
        batch.put("skipped", new ArrayList<String>());
        batch.put("notices", new ArrayList<String>());
        batch.put("completed", new ArrayList<String>());
        return batch;
    }

    public Map<String, Object> toState() {
        Map<String, Object> batch = new LinkedHashMap<>();
        batch.put("saved", new LinkedHashMap<>(saved));
        batch.put("skipped", new ArrayList<>(skipped));
        batch.put("notices", new ArrayList<>(notices));
        batch.put("completed", new ArrayList<>(completed));
        return batch;
    }

    public InspectionBatch withSkipped(String fragment) {
        List<String> all = new ArrayList<>(skipped);
        all.add(fragment);
        return new InspectionBatch(saved, all, notices, completed);
    }

    public InspectionBatch withNotice(String notice) {
        List<String> all = new ArrayList<>(notices);
        all.add(notice);
        return new InspectionBatch(saved, skipped, all, completed);
    }

    public InspectionBatch withSaved(String stepId, String value) {
        Map<String, String> all = new LinkedHashMap<>(saved);
        all.put(stepId, value);
        return new InspectionBatch(all, skipped, notices, completed);
    }

    public InspectionBatch withCompleted(List<String> groupNames) {
        return new InspectionBatch(saved, skipped, notices, groupNames);
    }
}
