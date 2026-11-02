package ru.sbrf.cpri.agent.support;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import ru.sbrf.cpri.agent.domain.model.LlmCall;
import ru.sbrf.cpri.agent.service.client.LlmGateway;

/** Скриптуемая модель для тестов: на каждую функцию — обработчик, который строит аргументы по запросу. */
public class FakeLlm implements LlmGateway {

    private final Map<String, Function<LlmCall, Map<String, Object>>> handlers = new LinkedHashMap<>();
    private final List<LlmCall> calls = Collections.synchronizedList(new ArrayList<>());
    private volatile RuntimeException failure;

    public FakeLlm on(String function, Function<LlmCall, Map<String, Object>> handler) {
        handlers.put(function, handler);
        return this;
    }

    public FakeLlm on(String function, Map<String, Object> result) {
        return on(function, call -> result);
    }

    /** Все вызовы модели падают с этим исключением, пока не вызван {@link #recover()}. */
    public void failWith(RuntimeException error) {
        this.failure = error;
    }

    public void recover() {
        this.failure = null;
    }

    public void reset() {
        handlers.clear();
        calls.clear();
        failure = null;
    }

    public List<LlmCall> calls() {
        return List.copyOf(calls);
    }

    public long count(String function) {
        return calls().stream().filter(c -> c.getFunction().getName().equals(function)).count();
    }

    @Override
    public Map<String, Object> call(LlmCall call) {
        calls.add(call);
        if (failure != null) {
            throw failure;
        }
        Function<LlmCall, Map<String, Object>> handler = handlers.get(call.getFunction().getName());
        return handler == null ? Map.of() : handler.apply(call);
    }
}
