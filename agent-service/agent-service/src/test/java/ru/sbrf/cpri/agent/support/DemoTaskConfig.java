package ru.sbrf.cpri.agent.support;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import ru.sbrf.cpri.agent.enums.Scope;
import ru.sbrf.cpri.agent.task.spi.BranchHandler;
import ru.sbrf.cpri.agent.task.spi.BranchResult;
import ru.sbrf.cpri.agent.task.spi.ExitDecision;
import ru.sbrf.cpri.agent.task.spi.QuestionDefinition;
import ru.sbrf.cpri.agent.task.spi.SessionStateView;
import ru.sbrf.cpri.agent.task.spi.StageDefinition;
import ru.sbrf.cpri.agent.task.spi.StepChain;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepFunction;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;
import ru.sbrf.cpri.agent.task.spi.TaskDefinition;
import ru.sbrf.cpri.agent.task.spi.Transition;

/**
 * Тестовая задача DEMO: механизмы движка, которых нет в обследовании. Этап «collect» собирает значение: «auto» завершает
 * этап без вопроса, «ask…» просит подтверждение, «bad» — негативный исход; вопрос «what_value» только читает. Этап «done»
 * последний.
 */
@TestConfiguration
public class DemoTaskConfig {

    /** Ответ шага; если значение содержит «pay», шаг кладёт его в {@code payload} под заданным ключом: дополнительные поля ответа для клиента. */
    private static Map<String, Object> replyWithPayloadForPay(String reply, String value, String payloadKey) {
        return value != null && value.contains("pay") ? Map.of("reply", reply, "payload", Map.of(payloadKey, value)) : Map.of("reply", reply);
    }

    @Bean
    public TaskDefinition demoTask() {
        StepFunction collect = step("collect_value", ctx -> ctx.getText().contains("bad") ? StepOutcome.negative("bad_value")
                : StepOutcome.ok(replyWithPayloadForPay("Принято: " + ctx.getText(), ctx.getText(), "collected"), Map.of("value", ctx.getText())));
        StepFunction apply = step("apply", ctx -> StepOutcome.ok(replyWithPayloadForPay("Применено: " + ctx.getState().string("collect", "value"),
                ctx.getState().string("collect", "value"), "applied")));
        StepFunction echo = step("echo", ctx -> StepOutcome.ok(Map.of("reply", "эхо")));
        // Вопрос пытается изменить состояние, но изменение не должно примениться.
        StepFunction answer = step("answer_value", ctx -> StepOutcome.ok(Map.of("reply", "Значение: " + ctx.getState().string("collect", "value")),
                Map.of("value", "HACKED")));
        BranchHandler branches = ctx -> ctx.getStep().getText().contains("pay") ? BranchResult.reply("Плохое значение", List.of(), Map.of("rejected", ctx.getStep().getText()))
                : BranchResult.reply("Плохое значение");

        StageDefinition collectStage = new StageDefinition() {
            @Override
            public String id() {
                return "collect";
            }

            @Override
            public StepChain dialogChain() {
                return StepChain.of("collect_value");
            }

            @Override
            public BranchHandler branches() {
                return branches;
            }

            @Override
            public Transition nextTransition(SessionStateView state) {
                String value = state.string("collect", "value");
                if (value == null) {
                    return Transition.stay();
                }
                if (value.equals("auto")) {
                    return Transition.complete(Scope.STAGE);
                }
                return value.startsWith("ask") ? Transition.askConfirmation("Подтвердите?", Scope.STAGE) : Transition.stay();
            }

            @Override
            public ExitDecision exitCheck(SessionStateView state, Scope scope) {
                return state.has("collect", "value") ? ExitDecision.allowed() : ExitDecision.blocked("Сначала введите значение");
            }

            @Override
            public StepChain executionChain(Scope scope) {
                return StepChain.of("apply");
            }
        };
        StageDefinition doneStage = new StageDefinition() {
            @Override
            public String id() {
                return "done";
            }

            @Override
            public StepChain dialogChain() {
                return StepChain.of("echo");
            }

            @Override
            public BranchHandler branches() {
                return branches;
            }

            @Override
            public Transition nextTransition(SessionStateView state) {
                return Transition.stay();
            }

            @Override
            public String completionText(SessionStateView state, Scope scope) {
                return "Задача завершена";
            }
        };
        return new TaskDefinition() {
            @Override
            public String id() {
                return "DEMO";
            }

            @Override
            public String title() {
                return "Демо";
            }

            @Override
            public String description() {
                return "тестовая задача";
            }

            @Override
            public String serviceId() {
                return "demo-service";
            }

            @Override
            public List<StageDefinition> stages() {
                return List.of(collectStage, doneStage);
            }

            @Override
            public List<StepFunction> steps() {
                return List.of(collect, apply, echo, answer);
            }

            @Override
            public List<QuestionDefinition> questions() {
                return List.of(new QuestionDefinition("what_value", "какое значение введено", StepChain.of("answer_value")));
            }

            @Override
            public Set<Scope> finishIntents() {
                return Set.of(Scope.STAGE, Scope.TASK);
            }
        };
    }

    private static StepFunction step(String name, java.util.function.Function<StepContext, StepOutcome> body) {
        return new StepFunction() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public StepOutcome execute(StepContext ctx) {
                return body.apply(ctx);
            }
        };
    }
}
