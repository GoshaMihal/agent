package ru.sbrf.cpri.agent.task.spi;

import java.util.Map;
import lombok.Value;
import ru.sbrf.cpri.agent.enums.ClarificationAction;

/**
 * Разбор ответа на уточнение. ANSWER: {@code itemPayloadPatch} дополняет данные элемента, и он обрабатывается заново.
 * SKIP: элемент пропускается. UNRECOGNIZED: уточнение продолжается, {@code contextPatch} обновляет контекст вопроса.
 */
@Value
public class ClarificationResult {

    ClarificationAction action;
    Map<String, Object> itemPayloadPatch;
    Map<String, Object> statePatch;
    Map<String, Object> contextPatch;

    public ClarificationResult(ClarificationAction action, Map<String, Object> itemPayloadPatch, Map<String, Object> statePatch, Map<String, Object> contextPatch) {
        this.action = action;
        this.itemPayloadPatch = itemPayloadPatch == null ? Map.of() : itemPayloadPatch;
        this.statePatch = statePatch == null ? Map.of() : statePatch;
        this.contextPatch = contextPatch == null ? Map.of() : contextPatch;
    }

    public static ClarificationResult answer(Map<String, Object> itemPayloadPatch) {
        return new ClarificationResult(ClarificationAction.ANSWER, itemPayloadPatch, Map.of(), Map.of());
    }

    public static ClarificationResult skip(Map<String, Object> statePatch) {
        return new ClarificationResult(ClarificationAction.SKIP, Map.of(), statePatch, Map.of());
    }

    public static ClarificationResult unrecognized(Map<String, Object> contextPatch) {
        return new ClarificationResult(ClarificationAction.UNRECOGNIZED, Map.of(), Map.of(), contextPatch);
    }
}
