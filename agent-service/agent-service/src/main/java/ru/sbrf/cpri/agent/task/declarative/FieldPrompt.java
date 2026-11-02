package ru.sbrf.cpri.agent.task.declarative;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Value;
import ru.sbrf.cpri.agent.domain.model.OptionView;
import ru.sbrf.cpri.agent.task.spi.CollectedValues;
import ru.sbrf.cpri.agent.task.spi.FieldDefinition;

/** Просьба указать поле: текст и варианты, которые отдаёт источник (по уже собранным значениям: квартиры именно этого дома). */
@Value
class FieldPrompt {

    String text;
    List<OptionView> options;

    static FieldPrompt of(DeclarativeTexts texts, FieldDefinition field, CollectedValues values) {
        List<OptionView> options = field.hasOptions() ? field.getOptionsSource().options(values) : List.of();
        return new FieldPrompt(texts.ask(field), options);
    }

    /** Варианты в виде, в котором их читает движок из данных шага. */
    List<Map<String, Object>> optionData() {
        return toData(options);
    }

    static List<Map<String, Object>> toData(List<OptionView> options) {
        List<Map<String, Object>> data = new ArrayList<>();
        for (OptionView option : options) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", option.getId());
            item.put("label", option.getLabel());
            data.add(item);
        }
        return data;
    }
}
