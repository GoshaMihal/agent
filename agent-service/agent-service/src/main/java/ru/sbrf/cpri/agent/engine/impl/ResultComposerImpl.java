package ru.sbrf.cpri.agent.engine.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.domain.dto.MessageDto;
import ru.sbrf.cpri.agent.domain.dto.MessageItemDto;
import ru.sbrf.cpri.agent.domain.dto.StepResultDto;
import ru.sbrf.cpri.agent.domain.model.StepView;
import ru.sbrf.cpri.agent.engine.PlatformStep;
import ru.sbrf.cpri.agent.engine.ResultComposer;
import ru.sbrf.cpri.agent.enums.ItemStatus;
import ru.sbrf.cpri.agent.enums.MessageStatus;
import ru.sbrf.cpri.agent.enums.StepOutcomeKind;
import ru.sbrf.cpri.agent.enums.StepStatus;
import ru.sbrf.cpri.agent.task.spi.StepChain;

/** Шаги сообщения для polling: выполненные, ожидающие уточнения, пропущенные и ещё не начатые. */
@Component
public class ResultComposerImpl implements ResultComposer {

    @Override
    public List<StepView> steps(MessageDto message, List<StepResultDto> results, List<MessageItemDto> items) {
        List<StepView> views = new ArrayList<>();
        Set<Integer> mainDone = new HashSet<>();
        for (StepResultDto result : results) {
            boolean inLoop = result.getItemIndex() >= 0;
            if (!inLoop) {
                mainDone.add(result.getStepIndex());
            }
            views.add(new StepView(result.getStepName(), statusOf(result, items), result.getAttempt(), inLoop ? result.getItemIndex() + 1 : null,
                    inLoop ? items.size() : null));
        }
        List<String> plan = message.getPlan() == null || message.getPlan().isEmpty() ? List.of(PlatformStep.DETECT_INTENT) : message.getPlan();
        boolean firstMissing = true;
        for (int i = 0; i < plan.size(); i++) {
            if (mainDone.contains(i) || StepChain.LOOP.equals(plan.get(i))) {
                continue;
            }
            views.add(new StepView(plan.get(i), pendingStatus(message.getStatus(), firstMissing), 0, null, null));
            firstMissing = false;
        }
        return views;
    }

    private static StepStatus statusOf(StepResultDto result, List<MessageItemDto> items) {
        if (result.getOutcomeKind() == StepOutcomeKind.NEGATIVE && result.getItemIndex() >= 0) {
            boolean waiting = items.stream().anyMatch(i -> i.getItemIndex().equals(result.getItemIndex())
                    && i.getStatus() == ItemStatus.AWAITING_CLARIFICATION);
            return waiting ? StepStatus.AWAITING_CLARIFICATION : StepStatus.DONE;
        }
        return StepStatus.DONE;
    }

    private static StepStatus pendingStatus(MessageStatus status, boolean first) {
        return switch (status) {
            case DONE -> StepStatus.SKIPPED;
            case FAILED -> first ? StepStatus.FAILED : StepStatus.SKIPPED;
            case QUEUED, RUNNING -> first ? StepStatus.RUNNING : StepStatus.PENDING;
        };
    }
}
