package ru.sbrf.cpri.agent.mapper;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.domain.model.MessageResult;
import ru.sbrf.cpri.agent.domain.model.PendingQuestion;
import ru.sbrf.cpri.agent.domain.model.SuspendedLoop;
import ru.sbrf.cpri.agent.util.JsonUtils;

/** Преобразования json-полей сущностей в типы Domain DTO и обратно; используется мапперами. */
@Component
public class JsonMapping {

    private static final TypeReference<Map<String, Map<String, Object>>> NESTED = new TypeReference<>() {
    };
    private static final TypeReference<List<String>> STRINGS = new TypeReference<>() {
    };

    public String mapToJson(Map<String, Object> value) {
        return JsonUtils.toJson(value);
    }

    public Map<String, Object> jsonToMap(String json) {
        return JsonUtils.toMap(json);
    }

    public String nestedToJson(Map<String, Map<String, Object>> value) {
        return JsonUtils.toJson(value);
    }

    public Map<String, Map<String, Object>> jsonToNested(String json) {
        Map<String, Map<String, Object>> map = JsonUtils.fromJson(json, NESTED);
        return map == null ? new java.util.LinkedHashMap<>() : map;
    }

    public String listToJson(List<String> value) {
        return JsonUtils.toJson(value);
    }

    public List<String> jsonToList(String json) {
        List<String> list = JsonUtils.fromJson(json, STRINGS);
        return list == null ? List.of() : list;
    }

    public String pendingToJson(PendingQuestion value) {
        return JsonUtils.toJson(value);
    }

    public PendingQuestion jsonToPending(String json) {
        return JsonUtils.fromJson(json, PendingQuestion.class);
    }

    public String loopToJson(SuspendedLoop value) {
        return JsonUtils.toJson(value);
    }

    public SuspendedLoop jsonToLoop(String json) {
        return JsonUtils.fromJson(json, SuspendedLoop.class);
    }

    public String resultToJson(MessageResult value) {
        return JsonUtils.toJson(value);
    }

    public MessageResult jsonToResult(String json) {
        return JsonUtils.fromJson(json, MessageResult.class);
    }
}
