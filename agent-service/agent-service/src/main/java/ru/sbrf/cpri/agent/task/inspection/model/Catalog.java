package ru.sbrf.cpri.agent.task.inspection.model;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import ru.sbrf.cpri.agent.util.JsonUtils;

/** Группы и шаги сценария обследования: загружаются один раз при выборе обследования и лежат в состоянии сессии. */
public final class Catalog {

    private static final TypeReference<List<Group>> GROUPS = new TypeReference<>() {
    };
    private static final TypeReference<List<Map<String, Object>>> AS_MAPS = new TypeReference<>() {
    };

    private final List<Group> groups;
    private final Map<String, Step> byId = new LinkedHashMap<>();

    public Catalog(List<Group> groups) {
        this.groups = List.copyOf(groups);
        groups.forEach(g -> g.getSteps().forEach(s -> byId.put(s.getId(), s)));
    }

    /** Каталог из значения, сохранённого в состоянии; пустой, если значения нет. */
    public static Catalog fromState(Object value) {
        List<Group> groups = value == null ? null : JsonUtils.convert(value, GROUPS);
        return new Catalog(groups == null ? List.of() : groups);
    }

    /** Значение для сохранения в состоянии. */
    public List<Map<String, Object>> toState() {
        return JsonUtils.convert(groups, AS_MAPS);
    }

    public List<Group> groups() {
        return groups;
    }

    public List<Step> steps() {
        return List.copyOf(byId.values());
    }

    public Step step(String id) {
        return id == null ? null : byId.get(id);
    }

    public int size() {
        return byId.size();
    }

    public Group group(String id) {
        return groups.stream().filter(g -> g.getId().equals(id)).findFirst().orElse(null);
    }

    public static boolean isComplete(Group group, Set<String> filledStepIds) {
        return group.getSteps().stream().allMatch(s -> filledStepIds.contains(s.getId()));
    }
}
