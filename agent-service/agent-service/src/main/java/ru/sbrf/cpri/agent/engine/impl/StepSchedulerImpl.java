package ru.sbrf.cpri.agent.engine.impl;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.sbrf.cpri.agent.domain.dto.MessageDto;
import ru.sbrf.cpri.agent.domain.dto.MessageItemDto;
import ru.sbrf.cpri.agent.domain.dto.SessionDto;
import ru.sbrf.cpri.agent.domain.dto.SessionStateDto;
import ru.sbrf.cpri.agent.domain.dto.StepResultDto;
import ru.sbrf.cpri.agent.domain.model.MessageResult;
import ru.sbrf.cpri.agent.domain.model.OptionView;
import ru.sbrf.cpri.agent.domain.model.PendingQuestion;
import ru.sbrf.cpri.agent.domain.model.SuspendedLoop;
import ru.sbrf.cpri.agent.engine.LoopCoordinator;
import ru.sbrf.cpri.agent.engine.MessageFinisher;
import ru.sbrf.cpri.agent.engine.PlatformStep;
import ru.sbrf.cpri.agent.engine.StageMachine;
import ru.sbrf.cpri.agent.engine.StepContextFactory;
import ru.sbrf.cpri.agent.engine.StepResultCodec;
import ru.sbrf.cpri.agent.engine.StepScheduler;
import ru.sbrf.cpri.agent.engine.TaskStateManager;
import ru.sbrf.cpri.agent.enums.ClarificationAction;
import ru.sbrf.cpri.agent.enums.FlowKind;
import ru.sbrf.cpri.agent.enums.Intent;
import ru.sbrf.cpri.agent.enums.ItemStatus;
import ru.sbrf.cpri.agent.enums.MessageStatus;
import ru.sbrf.cpri.agent.enums.Scope;
import ru.sbrf.cpri.agent.enums.StageState;
import ru.sbrf.cpri.agent.kafka.StepCommandPublisher;
import ru.sbrf.cpri.agent.kafka.dto.StepCommandEvent;
import ru.sbrf.cpri.agent.service.dao.MessageDaoService;
import ru.sbrf.cpri.agent.service.dao.SessionDaoService;
import ru.sbrf.cpri.agent.service.dao.StepResultDaoService;
import ru.sbrf.cpri.agent.task.TaskRegistry;
import ru.sbrf.cpri.agent.task.spi.AskConfirmationTransition;
import ru.sbrf.cpri.agent.task.spi.BlockedExitDecision;
import ru.sbrf.cpri.agent.task.spi.BranchContext;
import ru.sbrf.cpri.agent.task.spi.BranchResult;
import ru.sbrf.cpri.agent.task.spi.ClarifyBranchResult;
import ru.sbrf.cpri.agent.task.spi.CompleteTransition;
import ru.sbrf.cpri.agent.task.spi.ExitDecision;
import ru.sbrf.cpri.agent.task.spi.NegativeStepOutcome;
import ru.sbrf.cpri.agent.task.spi.OkStepOutcome;
import ru.sbrf.cpri.agent.task.spi.QuestionDefinition;
import ru.sbrf.cpri.agent.task.spi.ReplyBranchResult;
import ru.sbrf.cpri.agent.task.spi.ReplyData;
import ru.sbrf.cpri.agent.task.spi.SessionStateView;
import ru.sbrf.cpri.agent.task.spi.StageDefinition;
import ru.sbrf.cpri.agent.task.spi.StepChain;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;
import ru.sbrf.cpri.agent.task.spi.TaskDefinition;
import ru.sbrf.cpri.agent.task.spi.Transition;

/**
 * Решает, что делать после шага, и ставит в очередь ближайший шаг, а не весь план. Сохраняет результат шага и изменение
 * состояния в одной транзакции, поэтому повторная доставка команды ничего не дублирует: по сохранённому результату
 * сообщение просто двигается дальше. Все решения о цикле, уточнении, переходе и завершении принимаются здесь.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StepSchedulerImpl implements StepScheduler {

    static final String CONFIRM_SCOPE = "confirmScope";
    static final String EXECUTION_SCOPE = "executionScope";

    private final MessageDaoService messages;
    private final SessionDaoService sessions;
    private final StepResultDaoService results;
    private final StepResultCodec codec;
    private final TaskStateManager states;
    private final LoopCoordinator loops;
    private final TaskRegistry registry;
    private final StageMachine stages;
    private final MessageFinisher finisher;
    private final StepCommandPublisher publisher;
    private final StepContextFactory contexts;

    /** Всё, что нужно решениям одного шага. Сессия обновляется после каждого сохранения: у неё есть версия. */
    private final class Run {
        private final MessageDto msg;
        private SessionDto session;
        private final SessionStateDto state;
        private final StepCommandEvent cmd;
        private final TaskDefinition task;
        private final StageDefinition stage;

        private Run(MessageDto msg, SessionDto session, SessionStateDto state, StepCommandEvent cmd) {
            this.msg = msg;
            this.session = session;
            this.state = state;
            this.cmd = cmd;
            this.task = registry.require(session.getTaskId());
            this.stage = registry.stage(task, session.getStage());
        }

        private void saveSession() {
            session = sessions.save(session);
        }

        private List<String> plan() {
            return msg.getPlan() == null || msg.getPlan().isEmpty() ? List.of(PlatformStep.DETECT_INTENT) : msg.getPlan();
        }

        private SessionStateView view() {
            return states.view(session, state);
        }
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void complete(StepCommandEvent cmd, StepOutcome outcome, Instant startedAt) {
        MessageDto msg = messages.findById(cmd.getMessageId()).orElse(null);
        SessionDto session = sessions.findById(cmd.getSessionId()).orElse(null);
        if (msg == null || session == null || msg.getStatus() == MessageStatus.DONE || msg.getStatus() == MessageStatus.FAILED) {
            return;
        }
        SessionStateDto state = states.load(session.getId());
        if (results.find(cmd.getMessageId(), cmd.getStepIndex(), cmd.getItemIndex()).isEmpty()) {
            results.save(codec.encode(cmd, outcome, startedAt));
            // Вопросы только читают: изменение состояния из шагов вопроса не применяется.
            if (outcome instanceof OkStepOutcome ok && msg.getFlow() != FlowKind.QUESTION && !ok.getStatePatch().isEmpty()) {
                states.applyPatch(state, session.getStage(), ok.getStatePatch());
                state = states.save(state);
            }
        }
        route(new Run(msg, session, state, cmd), outcome);
    }

    private void route(Run r, StepOutcome outcome) {
        if (outcome instanceof NegativeStepOutcome negative) {
            onNegative(r, negative);
            return;
        }
        OkStepOutcome ok = (OkStepOutcome) outcome;
        if (r.cmd.getItemIndex() >= 0) {
            afterItemStep(r);
        } else if (PlatformStep.DETECT_INTENT.equals(r.cmd.getStepName())) {
            afterIntent(r, ok);
        } else if (PlatformStep.RESOLVE_CLARIFICATION.equals(r.cmd.getStepName())) {
            afterClarification(r, ok);
        } else {
            afterMainStep(r, ok);
        }
    }

    // ------------------------------------------------------------------ основная цепочка и цикл

    private void afterMainStep(Run r, OkStepOutcome ok) {
        if (!ok.getItems().isEmpty()) {
            if (loops.all(r.msg.getId()).isEmpty()) {
                loops.createItems(r.msg.getId(), ok.getItems());
            }
            r.msg.setLoopIndex(r.cmd.getStepIndex());
            messages.save(r.msg);
            startLoop(r, r.cmd.getStepIndex());
            return;
        }
        advanceMain(r, r.cmd.getStepIndex() + 1);
    }

    private void advanceMain(Run r, int index) {
        List<String> plan = r.plan();
        if (index >= plan.size()) {
            finishChain(r);
            return;
        }
        String name = plan.get(index);
        if (StepChain.LOOP.equals(name)) {
            r.msg.setLoopIndex(index);
            messages.save(r.msg);
            startLoop(r, index);
            return;
        }
        publish(r, index, -1, name);
    }

    /** Берёт первый необработанный элемент; когда элементы кончились, идёт к шагам после цикла. */
    private void startLoop(Run r, int loopIndex) {
        while (true) {
            Optional<MessageItemDto> next = loops.nextPending(r.msg.getId());
            if (next.isEmpty()) {
                advanceMain(r, loopIndex + 1);
                return;
            }
            MessageItemDto item = next.get();
            StepChain chain = r.stage.itemChains().forKind(item.getKind());
            if (chain.getSteps().isEmpty()) {
                loops.mark(item, ItemStatus.DONE);
                continue;
            }
            publish(r, 0, item.getItemIndex(), chain.getSteps().get(0));
            return;
        }
    }

    private void afterItemStep(Run r) {
        MessageItemDto item = loops.find(r.msg.getId(), r.cmd.getItemIndex())
                .orElseThrow(() -> new IllegalStateException("Нет элемента " + r.cmd.getItemIndex()));
        StepChain chain = r.stage.itemChains().forKind(item.getKind());
        int next = r.cmd.getStepIndex() + 1;
        if (next < chain.getSteps().size()) {
            publish(r, next, item.getItemIndex(), chain.getSteps().get(next));
            return;
        }
        loops.mark(item, ItemStatus.DONE);
        startLoop(r, r.msg.getLoopIndex());
    }

    private void publish(Run r, int stepIndex, int itemIndex, String stepName) {
        publisher.publish(new StepCommandEvent(r.msg.getId(), r.session.getId(), stepIndex, itemIndex, stepName, 1));
    }

    // ------------------------------------------------------------------ намерение

    private void afterIntent(Run r, OkStepOutcome ok) {
        Intent intent = Intent.valueOf(String.valueOf(ok.getData().getOrDefault("intent", Intent.DIALOG.name())));
        r.msg.setIntent(intent);
        List<String> base = List.of(PlatformStep.DETECT_INTENT);
        switch (intent) {
            case QUESTION -> {
                Optional<QuestionDefinition> question = r.task.questions().stream()
                        .filter(q -> q.getName().equals(ok.getData().get("question"))).findFirst();
                if (question.isPresent()) {
                    begin(r, FlowKind.QUESTION, concat(base, question.get().getSteps().getSteps()));
                } else {
                    dialog(r, base);
                }
            }
            case FINISH_STAGE, FINISH_TASK -> {
                Scope scope = intent == Intent.FINISH_STAGE ? Scope.STAGE : Scope.TASK;
                ExitDecision decision = stages.exitCheck(r.stage, r.view(), scope);
                if (decision instanceof BlockedExitDecision blocked) {
                    finishWithReply(r, blocked.getHint(), List.of(), null);
                } else {
                    startExecution(r, scope, base);
                }
            }
            case CONFIRM -> startExecution(r, Scope.valueOf(String.valueOf(r.state.getFlags().getOrDefault(CONFIRM_SCOPE, Scope.TASK.name()))), base);
            case DECLINE -> {
                resumeActive(r);
                finishWithReply(r, r.stage.declinedText(r.view()), List.of(), null);
            }
            default -> dialog(r, base);
        }
    }

    private void dialog(Run r, List<String> base) {
        resumeActive(r);
        SuspendedLoop suspended = r.state.getSuspendedLoop();
        if (r.state.getPendingQuestion() != null && suspended != null) {
            List<String> plan = new ArrayList<>(base);
            plan.add(PlatformStep.RESOLVE_CLARIFICATION);
            plan.add(StepChain.LOOP);
            plan.addAll(suspended.getAfterSteps());
            begin(r, FlowKind.RESUME, plan);
        } else {
            begin(r, FlowKind.DIALOG, concat(base, r.stage.dialogChain().getSteps()));
        }
    }

    /** Новые данные или отказ снимают ожидание подтверждения: этап снова ACTIVE. */
    private void resumeActive(Run r) {
        if (r.session.getStageState() == StageState.AWAITING_CONFIRMATION) {
            r.session.setStageState(StageState.ACTIVE);
            r.saveSession();
            r.state.getFlags().remove(CONFIRM_SCOPE);
            states.save(r.state);
        }
    }

    private void begin(Run r, FlowKind flow, List<String> plan) {
        r.msg.setFlow(flow);
        r.msg.setPlan(plan);
        messages.save(r.msg);
        advanceMain(r, 1);
    }

    /** Завершение этапа или задачи: шаги выполнения идут в ту же цепочку сообщения, затем сессия переходит дальше. */
    private void startExecution(Run r, Scope scope, List<String> basePlan) {
        r.state.setPendingQuestion(null);
        r.state.setSuspendedLoop(null);
        r.state.getFlags().remove(CONFIRM_SCOPE);
        r.state.getFlags().put(EXECUTION_SCOPE, scope.name());
        states.save(r.state);
        r.session.setStageState(StageState.EXECUTING);
        r.saveSession();
        r.msg.setFlow(FlowKind.EXECUTION);
        r.msg.setPlan(concat(basePlan, r.stage.executionChain(scope).getSteps()));
        messages.save(r.msg);
        advanceMain(r, basePlan.size());
    }

    // ------------------------------------------------------------------ конец цепочки

    private void finishChain(Run r) {
        FlowKind flow = r.msg.getFlow() == null ? FlowKind.DIALOG : r.msg.getFlow();
        switch (flow) {
            case DIALOG, RESUME -> {
                Transition transition = stages.evaluate(r.stage, r.view());
                if (transition instanceof AskConfirmationTransition ask) {
                    askConfirmation(r, ask);
                } else if (transition instanceof CompleteTransition complete) {
                    startExecution(r, complete.getScope(), r.plan());
                } else {
                    finishWithLastReply(r);
                }
            }
            case QUESTION -> finishWithLastReply(r);
            case EXECUTION -> completeExecution(r);
        }
    }

    private void askConfirmation(Run r, AskConfirmationTransition ask) {
        r.session.setStageState(StageState.AWAITING_CONFIRMATION);
        r.saveSession();
        r.state.getFlags().put(CONFIRM_SCOPE, ask.getScope().name());
        states.save(r.state);
        LastReply last = lastReply(r.msg);
        String text = last.getText() == null || last.getText().isBlank() ? ask.getText() : last.getText() + "\n" + ask.getText();
        finisher.finish(r.msg, r.session, new MessageResult(text, last.getOptions(), false, r.session.getStageState().name(), ask.getText(), payloadOf(r.msg)));
    }

    private void completeExecution(Run r) {
        Scope scope = Scope.valueOf(String.valueOf(r.state.getFlags().getOrDefault(EXECUTION_SCOPE, Scope.TASK.name())));
        SessionStateView before = r.view();
        LastReply last = lastReply(r.msg);
        boolean finished = stages.advance(r.task, r.session, scope);
        r.state.getFlags().remove(EXECUTION_SCOPE);
        states.save(r.state);
        String text = last.getText() == null || last.getText().isBlank() ? r.stage.completionText(before, scope) : last.getText();
        finisher.finish(r.msg, r.session, new MessageResult(text, last.getOptions(), finished, r.session.getStageState().name(), null, payloadOf(r.msg)));
    }

    private void finishWithLastReply(Run r) {
        LastReply last = lastReply(r.msg);
        finisher.finish(r.msg, r.session, new MessageResult(last.getText() == null ? "" : last.getText(), last.getOptions(),
                r.session.getStageState() == StageState.FINISHED, r.session.getStageState().name(), null, payloadOf(r.msg)));
    }

    private void finishWithReply(Run r, String text, List<OptionView> options, String pendingQuestion) {
        finishWithReply(r, text, options, pendingQuestion, Map.of());
    }

    /** Ответ ветви или уточнения: к полям шагов сообщения добавляются поля самой ветви. */
    private void finishWithReply(Run r, String text, List<OptionView> options, String pendingQuestion, Map<String, Object> branchPayload) {
        finisher.finish(r.msg, r.session, new MessageResult(text, options, r.session.getStageState() == StageState.FINISHED,
                r.session.getStageState().name(), pendingQuestion, ReplyPayload.withBranch(payloadOf(r.msg), branchPayload)));
    }

    // ------------------------------------------------------------------ негативные исходы и уточнение

    private void onNegative(Run r, NegativeStepOutcome negative) {
        abandonExecution(r);
        MessageItemDto item = r.cmd.getItemIndex() < 0 ? null : loops.find(r.msg.getId(), r.cmd.getItemIndex()).orElse(null);
        int attempts = item == null ? 0 : item.getClarificationAttempts();
        StepContext ctx = contexts.create(r.session, r.state, r.msg, r.cmd.getStepIndex(), r.cmd.getItemIndex(), r.cmd.getAttempt());
        BranchResult branch = r.stage.branches().handle(new BranchContext(ctx, r.cmd.getStepName(), negative.getKind(), negative.getPayload(),
                r.cmd.getItemIndex(), attempts));
        if (branch instanceof ClarifyBranchResult clarify) {
            if (item != null) {
                suspend(r, item, clarify);
            } else {
                finishWithReply(r, clarify.getText(), clarify.getOptions(), clarify.getText(), clarify.getPayload());
            }
        } else if (branch instanceof ReplyBranchResult reply) {
            finishWithReply(r, reply.getText(), reply.getOptions(), null, reply.getPayload());
        }
    }

    /**
     * Негативный исход шага выполнения (основной сервис отказал): этап не завершён, данные остаются, пользователь может поправить их
     * и подтвердить снова. Без этого сессия осталась бы в EXECUTING.
     */
    private void abandonExecution(Run r) {
        if (r.session.getStageState() != StageState.EXECUTING) {
            return;
        }
        r.session.setStageState(StageState.ACTIVE);
        r.saveSession();
        r.state.getFlags().remove(EXECUTION_SCOPE);
        states.save(r.state);
    }

    /** Элемент ждёт ответа, сообщение завершается, замок снимается, остальные элементы ждут в message_items. */
    private void suspend(Run r, MessageItemDto item, ClarifyBranchResult clarify) {
        loops.mark(item, ItemStatus.AWAITING_CLARIFICATION);
        List<String> plan = r.plan();
        int loopIndex = r.msg.getLoopIndex() == null ? 0 : r.msg.getLoopIndex();
        r.state.setPendingQuestion(new PendingQuestion(clarify.getKind(), clarify.getText(), clarify.getOptions(), item.getItemIndex(),
                item.getClarificationAttempts(), clarify.getContext()));
        r.state.setSuspendedLoop(new SuspendedLoop(r.msg.getId(), plan.subList(Math.min(loopIndex + 1, plan.size()), plan.size())));
        states.save(r.state);
        finishWithReply(r, clarify.getText(), clarify.getOptions(), clarify.getText(), clarify.getPayload());
    }

    /** Разбор ответа на уточнение: ответ, пропуск или всё остальное. */
    @SuppressWarnings("unchecked")
    private void afterClarification(Run r, OkStepOutcome ok) {
        PendingQuestion pending = r.state.getPendingQuestion();
        SuspendedLoop suspended = r.state.getSuspendedLoop();
        if (pending == null || suspended == null) {
            finishWithReply(r, "", List.of(), null);
            return;
        }
        ClarificationAction action = ClarificationAction.valueOf(String.valueOf(ok.getData().get("action")));
        loops.adopt(suspended.getOwnerMessageId(), r.msg.getId());
        MessageItemDto item = loops.find(r.msg.getId(), pending.getItemIndex())
                .orElseThrow(() -> new IllegalStateException("Нет элемента " + pending.getItemIndex()));
        switch (action) {
            case ANSWER -> {
                Map<String, Object> payload = new LinkedHashMap<>(item.getPayload());
                payload.putAll((Map<String, Object>) ok.getData().getOrDefault("itemPayloadPatch", Map.of()));
                item.setPayload(payload);
                item.setClarificationAttempts(item.getClarificationAttempts() + 1);
                item.setStatus(ItemStatus.PENDING);
                loops.save(item);
                clearPending(r);
                advanceMain(r, r.cmd.getStepIndex() + 1);
            }
            case SKIP -> {
                loops.mark(item, ItemStatus.SKIPPED_BY_USER);
                clearPending(r);
                advanceMain(r, r.cmd.getStepIndex() + 1);
            }
            case UNRECOGNIZED -> {
                item.setClarificationAttempts(item.getClarificationAttempts() + 1);
                loops.save(item);
                String reply = String.valueOf(ok.getData().get("reply"));
                Map<String, Object> context = new LinkedHashMap<>(pending.getContext());
                context.putAll((Map<String, Object>) ok.getData().getOrDefault("contextPatch", Map.of()));
                r.state.setPendingQuestion(pending.withAttempts(item.getClarificationAttempts()).withText(reply).withContext(context));
                r.state.setSuspendedLoop(new SuspendedLoop(r.msg.getId(), suspended.getAfterSteps()));
                states.save(r.state);
                finishWithReply(r, reply, pending.getOptions(), reply, Map.of());
            }
        }
    }

    private void clearPending(Run r) {
        r.state.setPendingQuestion(null);
        r.state.setSuspendedLoop(null);
        states.save(r.state);
    }

    // ------------------------------------------------------------------ помощники

    /** Дополнительные поля ответа: {@code payload} всех шагов этого сообщения. */
    private Map<String, Object> payloadOf(MessageDto msg) {
        return ReplyPayload.collect(results.findByMessage(msg.getId()).stream().map(codec::decode).toList());
    }

    /** Ответ последнего шага сообщения, который вернул {@code reply}; варианты берутся оттуда же. */
    @SuppressWarnings("unchecked")
    private LastReply lastReply(MessageDto msg) {
        List<StepResultDto> all = results.findByMessage(msg.getId());
        for (int i = all.size() - 1; i >= 0; i--) {
            if (!(codec.decode(all.get(i)) instanceof OkStepOutcome ok) || !(ok.getData().get(ReplyData.REPLY) instanceof String text) || text.isBlank()) {
                continue;
            }
            List<OptionView> options = new ArrayList<>();
            if (ok.getData().get(ReplyData.OPTIONS) instanceof List<?> raw) {
                raw.stream().filter(Map.class::isInstance).map(o -> (Map<String, Object>) o)
                        .forEach(o -> options.add(new OptionView(String.valueOf(o.get("id")), String.valueOf(o.get("label")))));
            }
            return new LastReply(text, options);
        }
        return new LastReply(null, List.of());
    }

    private static List<String> concat(List<String> first, List<String> second) {
        List<String> all = new ArrayList<>(first);
        all.addAll(second);
        return all;
    }
}
