package ru.sbrf.cpri.agent.task.projectreport.llm;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import ru.sbrf.cpri.agent.client.dto.ProjectKeyDto;
import ru.sbrf.cpri.agent.client.dto.ProjectKeyValueDto;
import ru.sbrf.cpri.agent.task.projectreport.model.Conditions;
import ru.sbrf.cpri.agent.task.projectreport.model.ReportParams;
import ru.sbrf.cpri.agent.task.projectreport.model.Term;
import ru.sbrf.cpri.agent.task.projectreport.report.ConditionsText;
import ru.sbrf.cpri.agent.util.AliasMap;

/** Тексты промптов разбора и поправки условий отчёта. */
final class ConditionsPrompts {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private static final String RULES = "Правила разбора значений:\n"
            + "1. Если рядом со значением названо название ключа — выбери из списка самый подходящий ключ (название может быть в другой "
            + "форме или сокращено).\n"
            + "2. Если названия ключа нет — угадай ключ по смыслу значения и подписям ключей (Самара — город, Ленина — улица). Если ключ "
            + "определить нельзя, верни key=unclear.\n"
            + "3. Союзы «и», «или» и запятая ничего не значат: каждое названное значение — отдельное условие, подходит проект, у которого "
            + "совпало хотя бы одно из них. Несколько значений одного ключа («город Самара и Казань») — тоже отдельные условия.\n"
            + "4. Дата отчёта и тип отчёта — не значения ключей проектов: «на 30 июня», «за прошлый месяц», «переформатирование», "
            + "«кассово-инкассаторские центры» в условия не включай.\n"
            + "5. Значение пиши словами пользователя, ничего не выдумывай и не исправляй.\n";

    private ConditionsPrompts() {
    }

    /** Первое сообщение: все условия берутся из него. */
    static String parse(AliasMap<ProjectKeyDto> keys, ReportParams params) {
        return "Пользователь составляет отчёт по проектам. В сообщении он называет значения ключей проектов — иногда вместе "
                + "с названием ключа («город Самара», «ТБ Поволжский банк»), иногда просто значение («Самара»). Разбери сообщение на условия: "
                + "каждое условие — значение и ключ, к которому оно относится.\n" + RULES + takenParams(params) + keyList(keys);
    }

    /** Поправка: модель возвращает только изменения, остальное остаётся как было. */
    static String correct(AliasMap<ProjectKeyDto> keys, Conditions current, ReportParams params) {
        return "Пользователь составляет отчёт по проектам. Агент уже понял условия, и новое сообщение пользователя их поправляет. "
                + "Верни ТОЛЬКО изменения. Условия, которых сообщение не касается, остаются как есть: не пересказывай их, не удаляй и не меняй.\n"
                + "\nТекущие условия (подходит проект, у которого совпало хотя бы одно):\n" + currentList(current)
                + "\nЧто может сделать сообщение:\n"
                + "- remove — убрать условия («Тольятти не нужен», «без улицы»): верни номера T.\n"
                + "- change — изменить условие: term=номер T и value, если поменялось значение («лучше Казань», «вместо Самары Тольятти»), "
                + "и/или key, если поменялся ключ («54 — это ТБ», «Ленина — это не улица, а город»). Меняй только то условие, о котором говорит "
                + "сообщение, а value и key, которые не менялись, не указывай.\n"
                + "- add — новые условия, которых ещё нет («и ещё Воронеж», «добавь ТБ Поволжский банк»), в том же виде, что при разборе.\n"
                + "Если пользователь отказывается от всего прежнего и называет условия заново («нет, мне нужно другое: …»), убери все текущие "
                + "условия и добавь новые.\n"
                + "Сообщение, которое поправляет только дату или тип отчёта («нет, на 1 июля», «давайте по реновации»), условий не касается: "
                + "не убирай и не меняй условия, верни пустой ответ. Слово «нет» в начале само по себе ничего не убирает.\n"
                + "Если сообщение ничего не меняет — ничего не возвращай.\n" + RULES + takenParams(params) + keyList(keys);
    }

    /**
     * Тип и дата отчёта берутся из сообщения отдельно. Слова типа («переформатирование», «КИЦ») нередко совпадают с названием или
     * значением реального ключа проектов, и без этого предупреждения модель делает из них условие.
     */
    private static String takenParams(ReportParams params) {
        StringBuilder text = new StringBuilder();
        if (params.hasType()) {
            text.append("Тип отчёта уже взят из сообщения отдельно: ").append(params.getType().getLabel()).append(" (").append(params.getType().getHints()).append(").\n");
        }
        if (params.hasDate()) {
            text.append("Дата отчёта уже взята из сообщения отдельно: ").append(params.getReportDate().format(DATE)).append(".\n");
        }
        if (text.length() > 0) {
            text.append("Слова, которыми пользователь назвал тип или дату, в условия не включай, даже если они похожи на название ключа или его значение.\n");
        }
        return text.toString();
    }

    private static String currentList(Conditions current) {
        StringBuilder sb = new StringBuilder();
        int number = 1;
        for (Term term : current.getTerms()) {
            sb.append('T').append(number++).append(": ").append(ConditionsText.term(term)).append('\n');
        }
        return sb.toString();
    }

    private static String keyList(AliasMap<ProjectKeyDto> keys) {
        StringBuilder sb = new StringBuilder("\nКлючи проектов (номер: название и известные значения):\n");
        keys.aliases().forEach(alias -> sb.append(alias).append(": ").append(describe(keys.resolve(alias))).append('\n'));
        return sb.toString();
    }

    private static String describe(ProjectKeyDto key) {
        List<ProjectKeyValueDto> values = key.getValues() == null ? List.of() : key.getValues();
        if (values.isEmpty()) {
            return key.getLabel();
        }
        return key.getLabel() + " (значения: " + values.stream().map(v -> v.getLabel() != null && !v.getLabel().isBlank() ? v.getLabel() : v.getValue())
                .collect(Collectors.joining("; ")) + ")";
    }
}
