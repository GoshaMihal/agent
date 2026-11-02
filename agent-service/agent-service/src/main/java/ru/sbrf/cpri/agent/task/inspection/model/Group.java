package ru.sbrf.cpri.agent.task.inspection.model;

import java.util.List;
import lombok.Value;

/** Группа шагов каталога сценария. */
@Value
public class Group {

    String id;
    String name;
    List<Step> steps;

    public Group(String id, String name, List<Step> steps) {
        this.id = id;
        this.name = name;
        this.steps = steps == null ? List.of() : List.copyOf(steps);
    }
}
