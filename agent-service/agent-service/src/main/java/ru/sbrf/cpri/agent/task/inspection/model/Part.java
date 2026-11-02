package ru.sbrf.cpri.agent.task.inspection.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Map;
import lombok.Value;
import ru.sbrf.cpri.agent.util.JsonUtils;

/**
 * Одна часть реплики — про один шаг и его значение. Всё словами пользователя; к шагу каталога часть привязывается шагами
 * цикла. Часть хранится как элемент цикла (message_items.payload).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@Value
public class Part {

    String fragment;
    String stepMention;
    String groupMention;
    String value;
    boolean changeExisting;
    String stepId;
    int attempts;

    public static Part of(String fragment, String stepMention, String groupMention, String value, boolean changeExisting) {
        return new Part(fragment, stepMention, groupMention, value, changeExisting, null, 0);
    }

    public static Part fromPayload(Map<String, Object> payload) {
        return JsonUtils.convert(payload, Part.class);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> toPayload() {
        return JsonUtils.convert(this, Map.class);
    }

    /** Как пользователь назвал шаг, а если не назвал — вся фраза. */
    public String mention() {
        return stepMention != null ? stepMention : fragment;
    }

    public Part withAttempts(int newAttempts) {
        return new Part(fragment, stepMention, groupMention, value, changeExisting, stepId, newAttempts);
    }
}
