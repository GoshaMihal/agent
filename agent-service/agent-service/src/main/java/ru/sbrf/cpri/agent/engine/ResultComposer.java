package ru.sbrf.cpri.agent.engine;

import java.util.List;
import ru.sbrf.cpri.agent.domain.dto.MessageDto;
import ru.sbrf.cpri.agent.domain.dto.MessageItemDto;
import ru.sbrf.cpri.agent.domain.dto.StepResultDto;
import ru.sbrf.cpri.agent.domain.model.StepView;

/** Шаги сообщения для polling: выполненные, ожидающие уточнения, пропущенные и ещё не начатые. */
public interface ResultComposer {

    /** Шаги сообщения для polling: выполненные, ожидающие уточнения, пропущенные и ещё не начатые. */
    List<StepView> steps(MessageDto message, List<StepResultDto> results, List<MessageItemDto> items);
}
