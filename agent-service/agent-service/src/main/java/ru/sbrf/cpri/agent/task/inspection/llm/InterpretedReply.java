package ru.sbrf.cpri.agent.task.inspection.llm;

import lombok.Value;
import ru.sbrf.cpri.agent.task.inspection.llm.ReplyInterpreter.Action;
import ru.sbrf.cpri.agent.task.inspection.model.Step;

/** Разобранный ответ: выбранный шаг, группа, шаг словами пользователя и значение. */
@Value
public class InterpretedReply {

    Action action;
    Step step;
    String group;
    String mention;
    String value;
}
