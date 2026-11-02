package ru.sbrf.cpri.agent.engine.impl;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.config.EngineProperties;
import ru.sbrf.cpri.agent.domain.dto.MessageDto;
import ru.sbrf.cpri.agent.domain.dto.MessageItemDto;
import ru.sbrf.cpri.agent.domain.dto.SessionStateDto;
import ru.sbrf.cpri.agent.domain.dto.StepResultDto;
import ru.sbrf.cpri.agent.domain.model.StepView;
import ru.sbrf.cpri.agent.engine.ResultComposer;
import ru.sbrf.cpri.agent.engine.RetryPolicy;
import ru.sbrf.cpri.agent.engine.StepResultCodec;
import ru.sbrf.cpri.agent.engine.TaskStateManager;
import ru.sbrf.cpri.agent.engine.impl.ResultComposerImpl;
import ru.sbrf.cpri.agent.engine.impl.RetryPolicyImpl;
import ru.sbrf.cpri.agent.engine.impl.StepResultCodecImpl;
import ru.sbrf.cpri.agent.engine.impl.TaskStateManagerImpl;
import ru.sbrf.cpri.agent.enums.ItemStatus;
import ru.sbrf.cpri.agent.enums.MessageStatus;
import ru.sbrf.cpri.agent.enums.StepOutcomeKind;
import ru.sbrf.cpri.agent.enums.StepStatus;
import ru.sbrf.cpri.agent.kafka.dto.StepCommandEvent;
import ru.sbrf.cpri.agent.task.spi.LoopItem;
import ru.sbrf.cpri.agent.task.spi.NegativeStepOutcome;
import ru.sbrf.cpri.agent.task.spi.OkStepOutcome;
import ru.sbrf.cpri.agent.task.spi.SessionStateView;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;
import ru.sbrf.cpri.agent.task.spi.StepResultEntry;
import ru.sbrf.cpri.agent.task.spi.StepResults;

class EngineUnitTest {

    private final StepResultCodec codec = new StepResultCodecImpl();
    private final UUID messageId = UUID.randomUUID();
    private final UUID sessionId = UUID.randomUUID();

    @Test
    void retryPolicyAllowsConfiguredAttemptsAndGrowsDelay() {
        EngineProperties properties = new EngineProperties();
        properties.setMaxAttempts(3);
        properties.setRetryDelay(Duration.ofSeconds(2));
        RetryPolicy policy = new RetryPolicyImpl(properties);

        assertThat(policy.canRetry(1)).isTrue();
        assertThat(policy.canRetry(2)).isTrue();
        assertThat(policy.canRetry(3)).as("третья попытка последняя").isFalse();
        assertThat(policy.delay(1)).isEqualTo(Duration.ofSeconds(2));
        assertThat(policy.delay(3)).isEqualTo(Duration.ofSeconds(6));
        assertThat(policy.delay(0)).isEqualTo(Duration.ofSeconds(2));
    }

    @Test
    void codecRoundTripsOkOutcomeWithItemsAndPatchIncludingNulls() {
        Map<String, Object> patch = new HashMap<>();
        patch.put("a", 1);
        patch.put("gone", null);
        OkStepOutcome ok = StepOutcome.split(List.of(new LoopItem("part", Map.of("v", "x"))), Map.of("reply", "ответ"), patch);
        StepCommandEvent cmd = new StepCommandEvent(messageId, sessionId, 1, -1, "structure_split", 2);

        StepResultDto stored = codec.encode(cmd, ok, Instant.now());
        OkStepOutcome decoded = (OkStepOutcome) codec.decode(stored);

        assertThat(stored.getOutcomeKind()).isEqualTo(StepOutcomeKind.OK);
        assertThat(stored.getAttempt()).isEqualTo(2);
        assertThat(stored.getItemIndex()).isEqualTo(-1);
        assertThat(decoded.getData()).containsEntry("reply", "ответ");
        assertThat(decoded.getItems()).containsExactly(new LoopItem("part", Map.of("v", "x")));
        assertThat(decoded.getStatePatch()).containsEntry("a", 1).containsEntry("gone", null);
    }

    @Test
    void codecRoundTripsNegativeOutcomeWithKindAndPayload() {
        StepCommandEvent cmd = new StepCommandEvent(messageId, sessionId, 0, 2, "resolve_step", 1);

        StepResultDto stored = codec.encode(cmd, StepOutcome.negative("step_not_found", Map.of("k", "v")), Instant.now());
        NegativeStepOutcome decoded = (NegativeStepOutcome) codec.decode(stored);

        assertThat(stored.getOutcomeKind()).isEqualTo(StepOutcomeKind.NEGATIVE);
        assertThat(stored.getNegativeKind()).isEqualTo("step_not_found");
        assertThat(decoded.getKind()).isEqualTo("step_not_found");
        assertThat(decoded.getPayload()).containsEntry("k", "v");
    }

    @Test
    void statePatchTargetsCurrentStageOrExplicitStageAndRemovesNulls() {
        TaskStateManager manager = new TaskStateManagerImpl(null);
        SessionStateDto state = SessionStateDto.builder().data(new LinkedHashMap<>()).flags(new LinkedHashMap<>()).build();
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("own", "значение");
        patch.put("other/field", 5);
        patch.put("temp", "будет удалено");
        manager.applyPatch(state, "one", patch);
        Map<String, Object> removal = new HashMap<>();
        removal.put("temp", null);

        manager.applyPatch(state, "one", removal);

        assertThat(state.getData().get("one")).containsEntry("own", "значение").doesNotContainKey("temp");
        assertThat(state.getData().get("other")).containsEntry("field", 5);
        SessionStateView view = manager.view(sessionOf("one"), state);
        assertThat(view.string("one", "own")).isEqualTo("значение");
        assertThat(view.integer("other", "field")).isEqualTo(5);
        assertThat(view.has("other", "missing")).isFalse();
        assertThat(view.data("nowhere")).isEmpty();
        assertThat(view.map("one", "own")).as("не карта — пустая карта").isEmpty();
        assertThat(view.list("one", "own")).isEmpty();
    }

    private static ru.sbrf.cpri.agent.domain.dto.SessionDto sessionOf(String stage) {
        return ru.sbrf.cpri.agent.domain.dto.SessionDto.builder().stage(stage).stageState(ru.sbrf.cpri.agent.enums.StageState.ACTIVE).build();
    }

    @Test
    void stepResultsFindTheLastOutcomeOfAStep() {
        StepResults results = new StepResults(List.of(
                new StepResultEntry("write", 0, StepOutcome.negative("x")),
                new StepResultEntry("write", 0, StepOutcome.ok(Map.of("v", 1))),
                new StepResultEntry("write", 1, StepOutcome.ok(Map.of("v", 2)))));

        assertThat(results.data("write", 0)).containsEntry("v", 1);
        assertThat(results.data("write", 1)).containsEntry("v", 2);
        assertThat(results.data("write", 2)).isEmpty();
        assertThat(results.find("nope", -1)).isEmpty();
        assertThat(StepResults.empty().all()).isEmpty();
    }

    @Test
    void composerMarksUnexecutedStepsByMessageStatusAndShowsLoopProgress() {
        ResultComposer composer = new ResultComposerImpl();
        MessageDto done = MessageDto.builder().id(messageId).status(MessageStatus.DONE).plan(List.of("detect_intent", "split", "@loop", "summarize")).build();
        StepResultDto intent = result(0, -1, "detect_intent", StepOutcomeKind.OK);
        StepResultDto split = result(1, -1, "split", StepOutcomeKind.OK);
        StepResultDto negativeInLoop = result(0, 1, "resolve_step", StepOutcomeKind.NEGATIVE);
        List<MessageItemDto> items = List.of(item(0, ItemStatus.DONE), item(1, ItemStatus.AWAITING_CLARIFICATION), item(2, ItemStatus.PENDING));

        List<StepView> views = composer.steps(done, List.of(intent, split, negativeInLoop), items);

        assertThat(views).extracting(StepView::getName).containsExactly("detect_intent", "split", "resolve_step", "summarize");
        assertThat(views.get(2).getStatus()).isEqualTo(StepStatus.AWAITING_CLARIFICATION);
        assertThat(views.get(2).getItem()).isEqualTo(2);
        assertThat(views.get(2).getOf()).isEqualTo(3);
        assertThat(views.get(3).getStatus()).as("после уточнения оставшийся шаг пропущен").isEqualTo(StepStatus.SKIPPED);
    }

    @Test
    void composerShowsRunningAndPendingForActiveMessageAndFailedForBrokenOne() {
        ResultComposer composer = new ResultComposerImpl();
        List<String> plan = List.of("detect_intent", "a", "b");
        MessageDto running = MessageDto.builder().id(messageId).status(MessageStatus.RUNNING).plan(plan).build();
        MessageDto failed = MessageDto.builder().id(messageId).status(MessageStatus.FAILED).plan(plan).build();
        MessageDto fresh = MessageDto.builder().id(messageId).status(MessageStatus.QUEUED).build();
        List<StepResultDto> first = List.of(result(0, -1, "detect_intent", StepOutcomeKind.OK));

        assertThat(composer.steps(running, first, List.of())).extracting(StepView::getStatus)
                .containsExactly(StepStatus.DONE, StepStatus.RUNNING, StepStatus.PENDING);
        assertThat(composer.steps(failed, first, List.of())).extracting(StepView::getStatus)
                .containsExactly(StepStatus.DONE, StepStatus.FAILED, StepStatus.SKIPPED);
        assertThat(composer.steps(fresh, List.of(), List.of())).extracting(StepView::getName, StepView::getStatus)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("detect_intent", StepStatus.RUNNING));
    }

    private StepResultDto result(int stepIndex, int itemIndex, String name, StepOutcomeKind kind) {
        return StepResultDto.builder().messageId(messageId).stepIndex(stepIndex).itemIndex(itemIndex).stepName(name).outcomeKind(kind)
                .attempt(1).build();
    }

    private MessageItemDto item(int index, ItemStatus status) {
        return MessageItemDto.builder().messageId(messageId).itemIndex(index).kind("part").status(status).clarificationAttempts(0).build();
    }
}
