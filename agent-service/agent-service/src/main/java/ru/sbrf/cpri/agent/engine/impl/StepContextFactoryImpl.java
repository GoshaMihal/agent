package ru.sbrf.cpri.agent.engine.impl;

import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.domain.dto.MessageDto;
import ru.sbrf.cpri.agent.domain.dto.MessageItemDto;
import ru.sbrf.cpri.agent.domain.dto.SessionDto;
import ru.sbrf.cpri.agent.domain.dto.SessionStateDto;
import ru.sbrf.cpri.agent.engine.LoopCoordinator;
import ru.sbrf.cpri.agent.engine.StepContextFactory;
import ru.sbrf.cpri.agent.engine.StepResultCodec;
import ru.sbrf.cpri.agent.engine.TaskStateManager;
import ru.sbrf.cpri.agent.service.dao.StepResultDaoService;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepResultEntry;
import ru.sbrf.cpri.agent.task.spi.StepResults;
import ru.sbrf.cpri.agent.util.IdempotencyKeys;

/** Собирает контекст шага: идентификаторы, ключ идемпотентности, состояние, результаты предыдущих шагов и элемент цикла. */
@Component
@RequiredArgsConstructor
public class StepContextFactoryImpl implements StepContextFactory {

    private final StepResultDaoService results;
    private final StepResultCodec codec;
    private final TaskStateManager states;
    private final LoopCoordinator loops;

    @Override
    public StepContext create(SessionDto session, SessionStateDto state, MessageDto message, int stepIndex, int itemIndex, int attempt) {
        List<StepResultEntry> entries = new ArrayList<>();
        results.findByMessage(message.getId())
                .forEach(r -> entries.add(new StepResultEntry(r.getStepName(), r.getItemIndex(), codec.decode(r))));
        var item = itemIndex < 0 ? null : loops.find(message.getId(), itemIndex).map(MessageItemDto::getPayload).orElse(null);
        return new StepContext(session.getId(), message.getId(), session.getUserId(), session.getTaskId(), session.getStage(),
                session.getStageState(), stepIndex, itemIndex, attempt, IdempotencyKeys.of(message.getId(), stepIndex, itemIndex),
                message.getText(), states.view(session, state), new StepResults(entries), item);
    }
}
