package ru.sbrf.cpri.agent.engine.impl;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.domain.dto.SessionDto;
import ru.sbrf.cpri.agent.domain.dto.SessionStateDto;
import ru.sbrf.cpri.agent.engine.TaskStateManager;
import ru.sbrf.cpri.agent.service.dao.SessionStateDaoService;
import ru.sbrf.cpri.agent.task.spi.SessionStateView;

/** Состояние задачи: чтение для функций шагов и применение {@code statePatch} из исходов шагов. */
@Component
@RequiredArgsConstructor
public class TaskStateManagerImpl implements TaskStateManager {

    private final SessionStateDaoService dao;

    @Override
    public SessionStateDto create(UUID sessionId) {
        return dao.save(SessionStateDto.builder().sessionId(sessionId).data(new LinkedHashMap<>()).flags(new LinkedHashMap<>()).build());
    }

    @Override
    public SessionStateDto load(UUID sessionId) {
        SessionStateDto state = dao.load(sessionId).orElseGet(() -> create(sessionId));
        if (state.getData() == null) {
            state.setData(new LinkedHashMap<>());
        }
        if (state.getFlags() == null) {
            state.setFlags(new LinkedHashMap<>());
        }
        return state;
    }

    @Override
    public SessionStateDto save(SessionStateDto state) {
        return dao.save(state);
    }

    @Override
    public SessionStateView view(SessionDto session, SessionStateDto state) {
        return new SessionStateView(session.getStage(), session.getStageState(), state.getData(), state.getPendingQuestion());
    }

    @Override
    public void applyPatch(SessionStateDto state, String currentStage, Map<String, Object> patch) {
        patch.forEach((key, value) -> {
            int slash = key.indexOf('/');
            String stage = slash < 0 ? currentStage : key.substring(0, slash);
            String field = slash < 0 ? key : key.substring(slash + 1);
            Map<String, Object> values = state.getData().computeIfAbsent(stage, s -> new LinkedHashMap<>());
            if (value == null) {
                values.remove(field);
            } else {
                values.put(field, value);
            }
        });
    }
}
