package ru.sbrf.cpri.agent.task.spi;

/** Цепочки шагов элементов цикла: для разных видов элементов шаги и ветви могут отличаться. */
@FunctionalInterface
public interface ItemChains {

    StepChain forKind(String kind);
}
