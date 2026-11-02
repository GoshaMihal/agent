package ru.sbrf.cpri.agent.engine.impl;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.domain.dto.MessageDto;
import ru.sbrf.cpri.agent.domain.dto.SessionDto;
import ru.sbrf.cpri.agent.domain.dto.SessionStateDto;
import ru.sbrf.cpri.agent.domain.dto.StepResultDto;
import ru.sbrf.cpri.agent.engine.MessageFinisher;
import ru.sbrf.cpri.agent.engine.PlatformStep;
import ru.sbrf.cpri.agent.engine.RetryPolicy;
import ru.sbrf.cpri.agent.engine.StepContextFactory;
import ru.sbrf.cpri.agent.engine.StepResultCodec;
import ru.sbrf.cpri.agent.engine.StepRunner;
import ru.sbrf.cpri.agent.engine.StepScheduler;
import ru.sbrf.cpri.agent.engine.TaskStateManager;
import ru.sbrf.cpri.agent.enums.ErrorCode;
import ru.sbrf.cpri.agent.enums.MessageStatus;
import ru.sbrf.cpri.agent.exceptions.ModelUnavailableException;
import ru.sbrf.cpri.agent.kafka.StepCommandPublisher;
import ru.sbrf.cpri.agent.kafka.dto.StepCommandEvent;
import ru.sbrf.cpri.agent.service.dao.MessageDaoService;
import ru.sbrf.cpri.agent.service.dao.SessionDaoService;
import ru.sbrf.cpri.agent.service.dao.StepResultDaoService;
import ru.sbrf.cpri.agent.task.TaskRegistry;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepFunction;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;
import ru.sbrf.cpri.agent.task.spi.TaskDefinition;
import ru.sbrf.cpri.agent.util.CurrentUser;
import ru.sbrf.cpri.agent.util.TraceContext;

/**
 * Выполняет одну команду шага: пропускает уже завершённый шаг, вызывает функцию, при техническом сбое планирует повтор с
 * задержкой, а после исчерпания повторов завершает сообщение со статусом FAILED.
 */
@Slf4j
@Component
public class StepRunnerImpl implements StepRunner {

    private final MessageDaoService messages;
    private final SessionDaoService sessions;
    private final StepResultDaoService results;
    private final TaskStateManager states;
    private final TaskRegistry registry;
    private final StepScheduler scheduler;
    private final MessageFinisher finisher;
    private final RetryPolicy retryPolicy;
    private final StepContextFactory contexts;
    private final StepCommandPublisher publisher;
    private final StepResultCodec codec;
    private final Map<String, StepFunction> platformSteps;

    public StepRunnerImpl(MessageDaoService messages, SessionDaoService sessions, StepResultDaoService results, TaskStateManager states,
            TaskRegistry registry, StepScheduler scheduler, MessageFinisher finisher, RetryPolicy retryPolicy,
            StepContextFactory contexts, StepCommandPublisher publisher, StepResultCodec codec, List<PlatformStep> platform) {
        this.messages = messages;
        this.sessions = sessions;
        this.results = results;
        this.states = states;
        this.registry = registry;
        this.scheduler = scheduler;
        this.finisher = finisher;
        this.retryPolicy = retryPolicy;
        this.contexts = contexts;
        this.publisher = publisher;
        this.codec = codec;
        this.platformSteps = platform.stream().collect(Collectors.toMap(StepFunction::name, Function.identity()));
    }

    @Override
    public void run(StepCommandEvent cmd) {
        Optional<MessageDto> found = messages.findById(cmd.getMessageId());
        if (found.isEmpty() || isTerminal(found.get())) {
            log.info("Команда {} пропущена: сообщение не найдено или уже обработано", cmd);
            return;
        }
        MessageDto message = found.get();
        Optional<SessionDto> foundSession = sessions.findById(cmd.getSessionId());
        if (foundSession.isEmpty()) {
            log.info("Команда {} пропущена: сессия удалена", cmd);
            return;
        }
        SessionDto session = foundSession.get();
        CurrentUser.set(session.getUserId());
        try (AutoCloseable ignored = TraceContext.with(session.getId(), message.getId(), cmd.getStepIndex())) {
            execute(cmd, message, session);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        } finally {
            CurrentUser.clear();
        }
    }

    private void execute(StepCommandEvent cmd, MessageDto message, SessionDto session) {
        Optional<StepResultDto> existing = results.find(cmd.getMessageId(), cmd.getStepIndex(), cmd.getItemIndex());
        if (existing.isPresent()) {
            // Повторная доставка команды: шаг уже выполнен, заново только двигаем сообщение дальше.
            scheduler.complete(cmd, codec.decode(existing.get()), Instant.now());
            return;
        }
        if (message.getStatus() == MessageStatus.QUEUED) {
            message.setStatus(MessageStatus.RUNNING);
            messages.save(message);
        }
        Instant started = Instant.now();
        StepOutcome outcome;
        try {
            SessionStateDto state = states.load(session.getId());
            StepFunction function = function(session, cmd.getStepName());
            StepContext ctx = contexts.create(session, state, message, cmd.getStepIndex(), cmd.getItemIndex(), cmd.getAttempt());
            outcome = function.execute(ctx);
        } catch (RuntimeException e) {
            onTechnicalFailure(cmd, message, session, e);
            return;
        }
        scheduler.complete(cmd, outcome, started);
    }

    private StepFunction function(SessionDto session, String name) {
        StepFunction platform = platformSteps.get(name);
        if (platform != null) {
            return platform;
        }
        TaskDefinition task = registry.require(session.getTaskId());
        return registry.function(task, name).orElseThrow(() -> new IllegalStateException("Шаг " + name + " не найден"));
    }

    private void onTechnicalFailure(StepCommandEvent cmd, MessageDto message, SessionDto session, RuntimeException error) {
        if (retryPolicy.canRetry(cmd.getAttempt())) {
            log.warn("Шаг {} упал на попытке {}. Повтор с задержкой", cmd.getStepName(), cmd.getAttempt(), error);
            publisher.publishDelayed(cmd.withAttempt(cmd.getAttempt() + 1), retryPolicy.delay(cmd.getAttempt()));
            return;
        }
        log.error("Шаг {} не выполнен после {} попыток", cmd.getStepName(), cmd.getAttempt(), error);
        ErrorCode code = error instanceof ModelUnavailableException ? ErrorCode.MODEL_UNAVAILABLE : ErrorCode.STEP_FAILED;
        finisher.fail(message, session, code, "Шаг " + cmd.getStepName() + ": " + error.getMessage());
    }

    private static boolean isTerminal(MessageDto message) {
        return message.getStatus() == MessageStatus.DONE || message.getStatus() == MessageStatus.FAILED;
    }
}
