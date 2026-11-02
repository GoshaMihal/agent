package ru.sbrf.cpri.agent.service;

import java.util.List;
import java.util.UUID;
import ru.sbrf.cpri.agent.domain.dto.MessageDto;
import ru.sbrf.cpri.agent.domain.model.HistoryEntry;
import ru.sbrf.cpri.agent.domain.model.MessageStatusView;

/** Сообщения сессии: приём, статус для polling, история. */
public interface MessageService {

    /** Занимает сессию, сохраняет сообщение и ставит его в очередь. Занятая сессия — SessionBusyException. */
    MessageDto accept(String userId, UUID sessionId, String text);

    MessageStatusView status(String userId, UUID sessionId, UUID messageId);

    List<HistoryEntry> history(String userId, UUID sessionId);
}
