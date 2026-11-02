package ru.sbrf.cpri.agent.task.spi;

import java.util.List;
import java.util.Map;
import lombok.Value;
import ru.sbrf.cpri.agent.domain.model.OptionView;
import ru.sbrf.cpri.agent.util.Maps;

/** Завершить сообщение готовым ответом. Оставшиеся шаги пропускаются, переход этапа не вычисляется. */
@Value
public class ReplyBranchResult implements BranchResult {

    String text;
    List<OptionView> options;
    /** Дополнительные поля ответа для клиента (см. {@link ReplyData#PAYLOAD}). */
    Map<String, Object> payload;

    public ReplyBranchResult(String text, List<OptionView> options, Map<String, Object> payload) {
        this.text = text;
        this.options = options == null ? List.of() : List.copyOf(options);
        this.payload = Maps.copy(payload);
    }
}
