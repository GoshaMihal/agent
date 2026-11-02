package ru.sbrf.cpri.agent.task.projectreport.report;

import java.util.stream.Collectors;
import ru.sbrf.cpri.agent.task.projectreport.model.Conditions;
import ru.sbrf.cpri.agent.task.projectreport.model.Term;

/** Условия словами пользователя: «Город = Самара; Город = Казань». */
public final class ConditionsText {

    private ConditionsText() {
    }

    public static String line(Conditions conditions) {
        return conditions.getTerms().stream().map(ConditionsText::term).collect(Collectors.joining("; "));
    }

    public static String term(Term term) {
        if (!term.hasKey()) {
            return "«" + term.getValue() + "» (ключ не определён)";
        }
        return (term.getKeyLabel() == null ? term.getKeyName() : term.getKeyLabel()) + " = " + term.getValue();
    }
}
