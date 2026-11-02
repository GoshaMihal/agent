package ru.sbrf.cpri.agent.task.spi;

/** Ветвь негативных исходов этапа: уточнение или готовый ответ. */
@FunctionalInterface
public interface BranchHandler {

    BranchResult handle(BranchContext ctx);
}
