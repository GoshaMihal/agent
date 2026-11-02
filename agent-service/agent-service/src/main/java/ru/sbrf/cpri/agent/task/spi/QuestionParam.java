package ru.sbrf.cpri.agent.task.spi;

import lombok.Value;

/** Аргумент вопроса: модель достаёт его из текста сообщения. */
@Value
public class QuestionParam {

    String name;
    String description;
}
