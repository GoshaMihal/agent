package ru.sbrf.cpri.agent.task.spi;

import ru.sbrf.cpri.agent.domain.model.PendingQuestion;

/** Разбор ответа на уточнение (функция resolve_clarification) и текст повторного вопроса. */
public interface ClarificationHandler {

    /** Распознаёт ответ, прямое указание пропустить или «всё остальное». */
    ClarificationResult resolve(StepContext ctx, PendingQuestion question, String reply);

    /** Текст повторного вопроса; {@code attempts} — сколько раз по элементу уже уточняли. */
    String reaskText(StepContext ctx, PendingQuestion question, int attempts);
}
