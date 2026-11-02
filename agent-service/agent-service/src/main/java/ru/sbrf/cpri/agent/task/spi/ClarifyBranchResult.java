package ru.sbrf.cpri.agent.task.spi;

import java.util.List;
import java.util.Map;
import lombok.Value;
import ru.sbrf.cpri.agent.domain.model.OptionView;
import ru.sbrf.cpri.agent.util.Maps;

/**
 * Уточняющий вопрос. Внутри цикла элемент ждёт ответа, сообщение завершается, остальные элементы ждут. Вне цикла вопрос
 * просто показывается пользователю. {@code context} вернётся в {@link ClarificationHandler}.
 */
@Value
public class ClarifyBranchResult implements BranchResult {

    String kind;
    String text;
    List<OptionView> options;
    Map<String, Object> context;
    /** Дополнительные поля ответа для клиента (см. {@link ReplyData#PAYLOAD}). */
    Map<String, Object> payload;

    public ClarifyBranchResult(String kind, String text, List<OptionView> options, Map<String, Object> context, Map<String, Object> payload) {
        this.kind = kind;
        this.text = text;
        this.options = options == null ? List.of() : List.copyOf(options);
        this.context = Maps.copy(context);
        this.payload = Maps.copy(payload);
    }
}
