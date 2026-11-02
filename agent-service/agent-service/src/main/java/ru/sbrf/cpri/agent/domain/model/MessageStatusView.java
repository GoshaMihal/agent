package ru.sbrf.cpri.agent.domain.model;

import java.util.List;
import lombok.Value;
import ru.sbrf.cpri.agent.domain.dto.MessageDto;

/** Сообщение с шагами обработки. */
@Value
public class MessageStatusView {

    MessageDto message;
    List<StepView> steps;
}
