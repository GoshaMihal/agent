package ru.sbrf.cpri.agent.engine;

import ru.sbrf.cpri.agent.kafka.dto.StepCommandEvent;

/**
 * Выполняет одну команду шага: пропускает уже завершённый шаг, вызывает функцию, при техническом сбое планирует повтор с
 * задержкой, а после исчерпания повторов завершает сообщение со статусом FAILED.
 */
public interface StepRunner {

    /** Выполняет команду шага: завершённый шаг пропускается, технический сбой повторяется, после исчерпания повторов сообщение получает FAILED. */
    void run(StepCommandEvent cmd);
}
