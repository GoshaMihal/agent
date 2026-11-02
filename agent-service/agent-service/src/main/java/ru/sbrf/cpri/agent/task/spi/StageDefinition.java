package ru.sbrf.cpri.agent.task.spi;

import ru.sbrf.cpri.agent.enums.Scope;

/** Этап задачи: что происходит на сообщение диалога, как этап заканчивается и что выполняется при завершении. */
public interface StageDefinition {

    String id();

    /** Описание намерения «диалог» для модели, которая распознаёт намерение. */
    default String dialogDescription() {
        return "пользователь продолжает диалог по задаче";
    }

    /** Шаги на сообщение диалога. */
    StepChain dialogChain();

    default ItemChains itemChains() {
        return kind -> StepChain.EMPTY;
    }

    /** Ветви негативных исходов шагов этапа. */
    BranchHandler branches();

    /** Вычисляется после каждого обработанного сообщения диалога. */
    Transition nextTransition(SessionStateView state);

    /** Проверка выхода по просьбе пользователя. */
    default ExitDecision exitCheck(SessionStateView state, Scope scope) {
        return ExitDecision.allowed();
    }

    /** Шаги выполнения при завершении (EXECUTING): запросы в основной сервис и сообщение о результате. */
    default StepChain executionChain(Scope scope) {
        return StepChain.EMPTY;
    }

    /** Ответ, если ни один шаг выполнения не вернул свой. */
    default String completionText(SessionStateView state, Scope scope) {
        return "Готово.";
    }

    /** Ответ на отказ от подтверждения: пользователь продолжает диалог. */
    default String declinedText(SessionStateView state) {
        return "Хорошо, продолжаем.";
    }

    /** Завершение этапа завершает задачу: по умолчанию для последнего этапа или при завершении задачи. */
    default boolean completesTask(Scope scope, boolean lastStage) {
        return scope == Scope.TASK || lastStage;
    }
}
