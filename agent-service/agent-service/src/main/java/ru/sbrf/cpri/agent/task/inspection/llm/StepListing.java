package ru.sbrf.cpri.agent.task.inspection.llm;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ru.sbrf.cpri.agent.task.inspection.model.AnswerType;
import ru.sbrf.cpri.agent.task.inspection.model.Step;
import ru.sbrf.cpri.agent.util.AliasMap;

/**
 * Шаги для промпта под короткими псевдонимами S1, S2, …: они же значения enum в схеме функции. Длинные идентификаторы
 * модель переписывает с ошибками и путает соседние шаги.
 */
public final class StepListing {

    private final AliasMap<Step> aliases;

    public StepListing(Collection<Step> steps) {
        this.aliases = new AliasMap<>("S", steps);
    }

    public List<String> aliases() {
        return aliases.aliases();
    }

    public boolean isEmpty() {
        return aliases.isEmpty();
    }

    /** Шаг по псевдониму, который вернула модель; null — не из списка. */
    public Step step(Object alias) {
        return aliases.resolve(alias);
    }

    /** «- S1 / Группа: "вопрос" (тип: …; варианты: …)» построчно. */
    public String render() {
        return aliases.render(StepListing::describe);
    }

    /** Названия шагов по группам: «Группа «X»:» и «- S1: вопрос»: для сверки названий. */
    public String renderNames() {
        Map<String, StringBuilder> byGroup = new LinkedHashMap<>();
        aliases.asMap().entrySet().stream().sorted(java.util.Comparator.comparingInt(e -> Integer.parseInt(e.getKey().substring(1))))
                .forEach(e -> byGroup.computeIfAbsent(e.getValue().getGroupName(), g -> new StringBuilder())
                        .append("- ").append(e.getKey()).append(": ").append(e.getValue().getQuestion()).append('\n'));
        StringBuilder sb = new StringBuilder();
        byGroup.forEach((group, lines) -> sb.append("Группа «").append(group).append("»:\n").append(lines));
        return sb.toString();
    }

    /** «Группа: "вопрос" (тип: …)» без идентификатора. */
    public static String describe(Step step) {
        StringBuilder sb = new StringBuilder().append(step.getGroupName()).append(": \"").append(step.getQuestion()).append("\" (");
        sb.append("тип: ").append(step.getType().label());
        if (step.getType() == AnswerType.NUMBER && step.getUnit() != null) {
            sb.append("; единица измерения: ").append(step.getUnit());
        }
        if (step.getType() == AnswerType.SELECT) {
            sb.append("; варианты: ").append(String.join("; ", step.getOptions()));
        }
        return sb.append(')').toString();
    }
}
