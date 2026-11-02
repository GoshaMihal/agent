package ru.sbrf.cpri.agent.engine.impl;

import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.sbrf.cpri.agent.config.EngineProperties;
import ru.sbrf.cpri.agent.domain.dto.MessageDto;
import ru.sbrf.cpri.agent.engine.MessageFinisher;
import ru.sbrf.cpri.agent.engine.StaleMessageSweeper;
import ru.sbrf.cpri.agent.enums.ErrorCode;
import ru.sbrf.cpri.agent.enums.MessageStatus;
import ru.sbrf.cpri.agent.service.dao.MessageDaoService;
import ru.sbrf.cpri.agent.service.dao.SessionDaoService;

/**
 * Страховка от вечного замка: если команда потерялась (процесс упал между фиксацией и отправкой, отложенный повтор не
 * сработал), сообщение, которое давно не двигается, получает FAILED, и сессия освобождается.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StaleMessageSweeperImpl implements StaleMessageSweeper {

    private final MessageDaoService messages;
    private final SessionDaoService sessions;
    private final MessageFinisher finisher;
    private final EngineProperties properties;

    @Override
    @Scheduled(fixedDelayString = "${agent.engine.sweep-interval-ms:60000}")
    @Transactional
    public void sweep() {
        sweep(Instant.now().minus(properties.getStuckAfter()));
    }

    @Override
    @Transactional
    public int sweep(Instant before) {
        List<MessageDto> stale = messages.findStale(List.of(MessageStatus.QUEUED, MessageStatus.RUNNING), before);
        stale.forEach(message -> sessions.findById(message.getSessionId())
                .ifPresent(session -> finisher.fail(message, session, ErrorCode.STUCK, "Сообщение не обработано вовремя")));
        return stale.size();
    }
}
