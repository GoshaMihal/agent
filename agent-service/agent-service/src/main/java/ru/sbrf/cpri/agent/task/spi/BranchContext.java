package ru.sbrf.cpri.agent.task.spi;

import java.util.Map;
import lombok.Value;

/**
 * Негативный исход шага. {@code itemIndex} равен -1 для шага вне цикла, {@code attempts} — сколько раз по этому элементу
 * уже уточняли (от него зависит текст: после ряда повторов сообщение предлагает пропустить элемент).
 */
@Value
public class BranchContext {

    StepContext step;
    String stepName;
    String negativeKind;
    Map<String, Object> payload;
    int itemIndex;
    int attempts;
}
