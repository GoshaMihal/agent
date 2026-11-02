package ru.sbrf.cpri.agent.domain.model;

import lombok.Value;

/** Задача для пользователя: техническое имя и название. */
@Value
public class TaskView {

    String id;
    String title;
}
