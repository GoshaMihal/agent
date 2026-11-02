package ru.sbrf.cpri.agent.support;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import ru.sbrf.cpri.agent.exceptions.ActionRejectedException;

/** Запись заявок на визит в основном сервисе: что и с каким ключом идемпотентности создано, отказ и сбой по требованию. */
public class FakeVisits {

    private final List<Map<String, Object>> created = Collections.synchronizedList(new ArrayList<>());
    private final List<String> keys = Collections.synchronizedList(new ArrayList<>());
    private final AtomicInteger counter = new AtomicInteger();
    private final AtomicInteger failures = new AtomicInteger();
    private volatile String rejection;

    public void reset() {
        created.clear();
        keys.clear();
        counter.set(0);
        failures.set(0);
        rejection = null;
    }

    /** Следующий запрос будет отклонён основным сервисом по бизнес-причине. */
    public void rejectNext(String reason) {
        this.rejection = reason;
    }

    /** Следующие {@code times} запросов упадут техническим сбоем. */
    public void failTimes(int times) {
        failures.set(times);
    }

    public Map<String, Object> create(Map<String, Object> request, String idempotencyKey) {
        keys.add(idempotencyKey);
        if (failures.getAndUpdate(n -> Math.max(0, n - 1)) > 0) {
            throw new IllegalStateException("основной сервис недоступен");
        }
        String reason = rejection;
        if (reason != null) {
            rejection = null;
            throw new ActionRejectedException(reason);
        }
        created.add(new LinkedHashMap<>(request));
        return Map.of("id", counter.incrementAndGet());
    }

    public List<Map<String, Object>> created() {
        return List.copyOf(created);
    }

    /** Ключи идемпотентности всех обращений, в том числе неудачных. */
    public List<String> keys() {
        return List.copyOf(keys);
    }
}
