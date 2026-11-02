package ru.sbrf.cpri.agent.engine.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.domain.dto.SessionDto;
import ru.sbrf.cpri.agent.engine.StageMachine;
import ru.sbrf.cpri.agent.enums.Scope;
import ru.sbrf.cpri.agent.enums.StageState;
import ru.sbrf.cpri.agent.task.TaskRegistry;
import ru.sbrf.cpri.agent.task.spi.ExitDecision;
import ru.sbrf.cpri.agent.task.spi.SessionStateView;
import ru.sbrf.cpri.agent.task.spi.StageDefinition;
import ru.sbrf.cpri.agent.task.spi.TaskDefinition;
import ru.sbrf.cpri.agent.task.spi.Transition;

/** Этапы задачи: переход после сообщения, проверка выхода и переход к следующему этапу или завершение задачи. */
@Component
@RequiredArgsConstructor
public class StageMachineImpl implements StageMachine {

    private final TaskRegistry registry;

    @Override
    public Transition evaluate(StageDefinition stage, SessionStateView state) {
        return stage.nextTransition(state);
    }

    @Override
    public ExitDecision exitCheck(StageDefinition stage, SessionStateView state, Scope scope) {
        return stage.exitCheck(state, scope);
    }

    @Override
    public boolean advance(TaskDefinition task, SessionDto session, Scope scope) {
        StageDefinition stage = registry.stage(task, session.getStage());
        var next = registry.nextStage(task, session.getStage());
        boolean finished = stage.completesTask(scope, next.isEmpty()) || next.isEmpty();
        if (finished) {
            session.setStageState(StageState.FINISHED);
        } else {
            session.setStage(next.get().id());
            session.setStageState(StageState.ACTIVE);
        }
        return finished;
    }
}
