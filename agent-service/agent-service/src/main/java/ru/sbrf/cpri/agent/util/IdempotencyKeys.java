package ru.sbrf.cpri.agent.util;

import java.util.UUID;

/** Ключ идемпотентности шага: платформа даёт его функции, безопасность повтора обеспечивает разработчик. */
public final class IdempotencyKeys {

    private IdempotencyKeys() {
    }

    public static String of(UUID messageId, int stepIndex, int itemIndex) {
        return messageId + ":" + stepIndex + ":" + itemIndex;
    }
}
