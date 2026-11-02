package ru.sbrf.cpri.agent.domain.model;

import lombok.Value;

/** Вариант ответа, который агент показывает пользователю. */
@Value
public class OptionView {

    String id;
    String label;
}
