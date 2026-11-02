package ru.sbrf.cpri.agent.engine;

import ru.sbrf.cpri.agent.task.spi.StepFunction;

/** Шаг самой платформы (detect_intent, resolve_clarification): доступен всем задачам. */
public interface PlatformStep extends StepFunction {

    String DETECT_INTENT = "detect_intent";
    String RESOLVE_CLARIFICATION = "resolve_clarification";
}
