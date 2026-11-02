package ru.sbrf.cpri.agent.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.module.paramnames.ParameterNamesModule;
import java.util.LinkedHashMap;
import java.util.Map;

/** Работа с json-полями сущностей и результатами шагов. */
public final class JsonUtils {

    // Неизменяемые классы создаются через конструктор: имена его параметров Jackson берёт у ParameterNamesModule (компилятор с -parameters).
    private static final ObjectMapper MAPPER = new ObjectMapper().registerModule(new ParameterNamesModule())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {
    };

    private JsonUtils() {
    }

    public static String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Не удалось сериализовать " + value.getClass().getSimpleName(), e);
        }
    }

    public static <T> T fromJson(String json, Class<T> type) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return MAPPER.readValue(json, type);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Не удалось разобрать json в " + type.getSimpleName(), e);
        }
    }

    public static <T> T fromJson(String json, TypeReference<T> type) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return MAPPER.readValue(json, type);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Не удалось разобрать json", e);
        }
    }

    /** Json-объект как изменяемая карта (пустая, если json пуст). */
    public static Map<String, Object> toMap(String json) {
        Map<String, Object> map = fromJson(json, MAP);
        return map == null ? new LinkedHashMap<>() : new LinkedHashMap<>(map);
    }

    /** Преобразует значение в другой тип через json: карта в запись и обратно. */
    public static <T> T convert(Object value, Class<T> type) {
        return value == null ? null : MAPPER.convertValue(value, type);
    }

    public static <T> T convert(Object value, TypeReference<T> type) {
        return value == null ? null : MAPPER.convertValue(value, type);
    }
}
