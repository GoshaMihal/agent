package ru.sbrf.cpri.agent.task.inspection.llm;

import java.util.List;
import lombok.Value;
import ru.sbrf.cpri.agent.task.inspection.model.Step;

/** Вопрос, на который отвечает пользователь. */
@Value
public class AskedQuestion {

    String kind;
    String text;
    String fragment;
    Step step;
    List<Step> candidates;
}
