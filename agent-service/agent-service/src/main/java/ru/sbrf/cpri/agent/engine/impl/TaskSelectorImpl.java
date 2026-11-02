package ru.sbrf.cpri.agent.engine.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.domain.model.LlmCall;
import ru.sbrf.cpri.agent.engine.TaskSelector;
import ru.sbrf.cpri.agent.service.client.LlmGateway;
import ru.sbrf.cpri.agent.task.TaskRegistry;
import ru.sbrf.cpri.agent.task.spi.TaskDefinition;
import ru.sbrf.cpri.agent.util.Args;
import ru.sbrf.cpri.agent.util.Schemas;

/** Определяет задачу по свободному тексту при создании сессии: форсированная функция select_task. */
@Component
@RequiredArgsConstructor
public class TaskSelectorImpl implements TaskSelector {

    public static final String FUNCTION = "select_task";

    private final TaskRegistry registry;
    private final LlmGateway llm;

    @Override
    public Optional<TaskDefinition> select(String text) {
        List<TaskDefinition> tasks = registry.all();
        if (tasks.isEmpty()) {
            return Optional.empty();
        }
        StringBuilder prompt = new StringBuilder("Пользователь пишет в чат-агента. Определи, какую задачу он хочет решить. Задачи:\n");
        List<String> values = new ArrayList<>();
        for (TaskDefinition task : tasks) {
            prompt.append("- ").append(task.id()).append(": ").append(task.description()).append('\n');
            values.add(task.id());
        }
        values.add(Schemas.UNCLEAR);
        prompt.append("Если по его словам понять нельзя или подходит несколько — верни ").append(Schemas.UNCLEAR)
                .append(". Ничего не выдумывай.");
        Map<String, Object> args = llm.call(LlmCall.of(prompt.toString(), text, Schemas.function(FUNCTION,
                "Выбирает задачу пользователя", Map.of("task", Schemas.oneOf(values, "Имя задачи или unclear")), "task")));
        String id = Args.text(args, "task");
        return id == null ? Optional.empty() : registry.find(id);
    }
}
