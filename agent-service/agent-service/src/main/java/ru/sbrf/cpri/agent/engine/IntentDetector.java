package ru.sbrf.cpri.agent.engine;

/**
 * Первый шаг любого сообщения: форсированная функция detect_intent. Модель только распознаёт намерение, а решение о
 * завершении принимает код этапа. Если по состоянию возможно единственное намерение, модель не вызывается.
 */
public interface IntentDetector extends PlatformStep {

    String FUNCTION = "detect_intent";
}
