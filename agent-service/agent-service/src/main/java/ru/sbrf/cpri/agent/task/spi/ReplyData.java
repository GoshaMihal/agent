package ru.sbrf.cpri.agent.task.spi;

/** Зарезервированные ключи данных шага ({@link OkStepOutcome#getData()}), из которых движок собирает ответ пользователю. */
public final class ReplyData {

    /** Текст ответа. Ответом сообщения становится текст последнего шага, который его вернул. */
    public static final String REPLY = "reply";
    /** Варианты ответа: список {@code {id, label}}. Берутся у того же шага, что и текст. */
    public static final String OPTIONS = "options";
    /**
     * Дополнительные поля ответа для клиента: карта, которая уходит в {@code result.payload}. Шаги сообщения дополняют её по очереди
     * (при одинаковом ключе побеждает более поздний шаг), ветвь негативного исхода может добавить свои поля. Нужна, когда клиенту,
     * кроме текста, нужны данные: например, идентификаторы проектов отчёта.
     */
    public static final String PAYLOAD = "payload";

    private ReplyData() {
    }
}
