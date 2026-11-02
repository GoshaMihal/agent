package ru.sbrf.cpri.agent.domain.model;

import java.util.List;
import java.util.Map;
import lombok.Value;
import ru.sbrf.cpri.agent.util.Maps;

/**
 * Вопрос агента, на который ждём ответ: элемент цикла стоит в AWAITING_CLARIFICATION.
 * {@code context} — данные, которые разработчик задачи кладёт в ветвь уточнения и читает при разборе ответа.
 */
@Value
public class PendingQuestion {

    String kind;
    String text;
    List<OptionView> options;
    int itemIndex;
    int attempts;
    Map<String, Object> context;

    public PendingQuestion(String kind, String text, List<OptionView> options, int itemIndex, int attempts, Map<String, Object> context) {
        this.kind = kind;
        this.text = text;
        this.options = options == null ? List.of() : List.copyOf(options);
        this.itemIndex = itemIndex;
        this.attempts = attempts;
        this.context = Maps.copy(context);
    }

    public PendingQuestion withAttempts(int newAttempts) {
        return new PendingQuestion(kind, text, options, itemIndex, newAttempts, context);
    }

    public PendingQuestion withText(String newText) {
        return new PendingQuestion(kind, newText, options, itemIndex, attempts, context);
    }

    public PendingQuestion withContext(Map<String, Object> newContext) {
        return new PendingQuestion(kind, text, options, itemIndex, attempts, newContext);
    }
}
