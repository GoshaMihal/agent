package ru.sbrf.cpri.agent.engine.impl;

import java.util.List;
import lombok.Value;
import ru.sbrf.cpri.agent.domain.model.OptionView;

/** Ответ последнего шага сообщения, который вернул {@code reply}, и варианты ответа оттуда же. Нужен только планировщику шагов. */
@Value
class LastReply {

    String text;
    List<OptionView> options;
}
