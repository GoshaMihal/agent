package ru.sbrf.cpri.agent.domain.model;

import java.util.List;
import java.util.Map;
import lombok.Value;
import ru.sbrf.cpri.agent.util.Maps;

/** Итог обработанного сообщения: хранится в messages.result и отдаётся при polling. */
@Value
public class MessageResult {

    String reply;
    List<OptionView> options;
    boolean finished;
    String stage;
    String pendingQuestion;
    /** Дополнительные поля ответа для клиента (см. {@code ReplyData.PAYLOAD}); пусто, если задача ничего не добавила. */
    Map<String, Object> payload;

    public MessageResult(String reply, List<OptionView> options, boolean finished, String stage, String pendingQuestion, Map<String, Object> payload) {
        this.reply = reply;
        this.options = options == null ? List.of() : List.copyOf(options);
        this.finished = finished;
        this.stage = stage;
        this.pendingQuestion = pendingQuestion;
        this.payload = Maps.copy(payload);
    }
}
