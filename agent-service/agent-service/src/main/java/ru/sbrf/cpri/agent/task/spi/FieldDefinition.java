package ru.sbrf.cpri.agent.task.spi;

import java.util.List;
import lombok.Value;
import ru.sbrf.cpri.agent.enums.FieldType;

/**
 * Поле, которое собирает типовой этап. {@code dependsOn} — поля, которые должны быть заполнены раньше (поле не запрашивается
 * и не проверяется, пока они пусты). {@code optionsSource} — варианты, из которых значение выбирается. {@code acceptEarly}
 * разрешает вводить значение заранее: пока этап не наступил, поле входит в схему {@code extract_fields} текущего этапа,
 * значение сохраняется за своим этапом, а при наступлении этапа запрос поля пропускается. Поля без пометки заранее не
 * извлекаются.
 */
@Value
public class FieldDefinition {

    String name;
    String description;
    FieldType type;
    boolean required;
    List<String> dependsOn;
    OptionsSource optionsSource;
    boolean acceptEarly;

    private FieldDefinition(String name, String description, FieldType type, boolean required, List<String> dependsOn,
            OptionsSource optionsSource, boolean acceptEarly) {
        if (name == null || name.isBlank() || !Character.isLetter(name.charAt(0))) {
            throw new IllegalArgumentException("Имя поля начинается с буквы: «" + name + "»");
        }
        this.name = name;
        this.description = description == null || description.isBlank() ? name : description;
        this.type = type == null ? FieldType.TEXT : type;
        this.required = required;
        this.dependsOn = dependsOn == null ? List.of() : List.copyOf(dependsOn);
        this.optionsSource = optionsSource;
        this.acceptEarly = acceptEarly;
    }

    /** Обязательное текстовое поле: этап не закончится, пока оно пусто. */
    public static FieldDefinition required(String name, String description) {
        return new FieldDefinition(name, description, FieldType.TEXT, true, List.of(), null, false);
    }

    /** Необязательное поле: принимается, но не запрашивается. */
    public static FieldDefinition optional(String name, String description) {
        return new FieldDefinition(name, description, FieldType.TEXT, false, List.of(), null, false);
    }

    public FieldDefinition asNumber() {
        return new FieldDefinition(name, description, FieldType.NUMBER, required, dependsOn, optionsSource, acceptEarly);
    }

    public FieldDefinition dependingOn(String... fields) {
        return new FieldDefinition(name, description, type, required, List.of(fields), optionsSource, acceptEarly);
    }

    public FieldDefinition withOptions(OptionsSource source) {
        return new FieldDefinition(name, description, type, required, dependsOn, source, acceptEarly);
    }

    public FieldDefinition acceptedEarly() {
        return new FieldDefinition(name, description, type, required, dependsOn, optionsSource, true);
    }

    public boolean hasOptions() {
        return optionsSource != null;
    }
}
