package ru.sbrf.cpri.agent.util;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Копии карт, допускающие null-значения (Map.copyOf их не принимает): данные частей реплики бывают неполными. */
public final class Maps {

    private Maps() {
    }

    public static <K, V> Map<K, V> copy(Map<K, V> source) {
        return source == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(source));
    }
}
