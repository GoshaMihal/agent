package ru.sbrf.cpri.agent.domain.model;

import java.util.List;
import lombok.Value;

/** Задача не определена: уточняющий вопрос со списком задач, сессия не создаётся. */
@Value
public class UnclearSessionResult implements CreateSessionResult {

    String reply;
    List<TaskView> tasks;
}
