package ru.sbrf.cpri.agent.task.declarative;

import java.util.List;
import lombok.Value;
import ru.sbrf.cpri.agent.domain.model.OptionView;
import ru.sbrf.cpri.agent.enums.ResolutionStatus;
import ru.sbrf.cpri.agent.task.spi.FieldValue;

/** Результат проверки значения поля: само значение, либо варианты, среди которых значение не нашлось, либо несоответствие типу. */
@Value
class Resolution {

    ResolutionStatus status;
    FieldValue value;
    List<OptionView> options;

    static Resolution resolved(FieldValue value) {
        return new Resolution(ResolutionStatus.RESOLVED, value, List.of());
    }

    static Resolution notFound(List<OptionView> options) {
        return new Resolution(ResolutionStatus.NOT_FOUND, null, options);
    }

    static Resolution unfit() {
        return new Resolution(ResolutionStatus.UNFIT, null, List.of());
    }

    boolean isResolved() {
        return status == ResolutionStatus.RESOLVED;
    }
}
