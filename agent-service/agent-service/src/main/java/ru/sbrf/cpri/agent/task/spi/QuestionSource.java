package ru.sbrf.cpri.agent.task.spi;

/** Источник данных вопроса: обычно GET в основной сервис через клиент домена. Результат пересказывает модель. */
@FunctionalInterface
public interface QuestionSource {

    Object fetch(QuestionContext ctx);
}
