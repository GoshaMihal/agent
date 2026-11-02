package ru.sbrf.cpri.agent.task.inspection.llm;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.inspection.model.Catalog;
import ru.sbrf.cpri.agent.task.inspection.model.Group;
import ru.sbrf.cpri.agent.task.inspection.model.Part;
import ru.sbrf.cpri.agent.task.inspection.model.Step;
import ru.sbrf.cpri.agent.domain.model.LlmCall;
import ru.sbrf.cpri.agent.service.client.LlmGateway;
import ru.sbrf.cpri.agent.util.Args;
import ru.sbrf.cpri.agent.util.Schemas;

/** Какие шаги каталога имел в виду пользователь: все подходящие по названию; выбор между ними делают по значению. */
@Component
@RequiredArgsConstructor
public class StepMatcher {

    public static final String FUNCTION = "match_steps";
    public static final String GROUP_FUNCTION = "select_group";
    /** В группе из одного-двух шагов оба могут законно совпасть по названию; в группе больше — нет. */
    public static final int WHOLE_GROUP_MIN_STEPS = 3;

    private final LlmGateway llm;

    public List<Step> candidates(Part part, Catalog catalog) {
        List<Step> byName = byName(part, catalog);
        if (coversWholeGroup(byName, catalog)) {
            // Модель перечислила целую группу или весь каталог — это сбой, а не сверка: спрашиваем ещё раз,
            // а если снова так — шаг не найден, и пользователя попросят назвать его точнее.
            byName = byName(part, catalog);
            if (coversWholeGroup(byName, catalog)) {
                byName = List.of();
            }
        }
        List<Step> found = withSameQuestion(byName, catalog);
        Group group = part.getGroupMention() == null ? null : namedGroup(part.getGroupMention(), catalog);
        if (group == null) {
            return found;
        }
        List<Step> inGroup = found.stream().filter(s -> s.getGroupId().equals(group.getId())).toList();
        // В названной группе такого шага нет — показываем найденные в других группах, пользователь выберет.
        return inGroup.isEmpty() ? found : inGroup;
    }

    private List<Step> byName(Part part, Catalog catalog) {
        StepListing listing = new StepListing(catalog.steps());
        String prompt = "Ты помогаешь заполнить обследование. Твоя задача — не угадать один шаг, а перечислить номера "
                + "ВСЕХ шагов, в названии которых есть всё, что пользователь назвал шагом (слова могут стоять в другой "
                + "форме или быть заменены синонимами), даже если в названии есть и другие слова. Выбор между "
                + "найденными шагами сделают потом — по значению и по тому, какие шаги уже заполнены.\n"
                + "Правила:\n"
                + "1. Дословное совпадение названия не отменяет более подробные. На «толщина основания» подходят и "
                + "\"Укажите толщину основания\", и \"Укажите толщину основания крыльца\"; на «толщина основания "
                + "крыльца» — только второй. На «тип финишного покрытия» подходят все названия, где есть «тип "
                + "финишного покрытия», — и короткое, и с уточнением «крыльца», «пандуса», «ступеней».\n"
                + "2. Просмотри КАЖДУЮ группу. Одинаковые названия в разных группах перечисли все.\n"
                + "3. Шаг, в названии которого есть лишь отдельные слова из названного (например, только «покрытие»), "
                + "не подходит.\n"
                + "4. Если шаг прямо не назван — перечисли шаги, о которых по смыслу говорит фраза.\n"
                + "5. Значение (если показано) — только для понимания фразы: подходит ли оно к шагу, проверят отдельно.\n"
                + "6. Если подходящих нет — пустой список. Ничего не выдумывай.\n"
                + "\nШаги по группам (номер: название):\n" + listing.renderNames();
        Map<String, Object> args = llm.call(LlmCall.matching(prompt, searchText(part), Schemas.function(FUNCTION,
                "Перечисляет шаги, в названии которых есть названное пользователем",
                Map.of("step_ids", Schemas.array(Map.of("type", "string"), "Номера всех подходящих шагов, например S12")), "step_ids")));
        return Args.list(args, "step_ids").stream().map(listing::step).filter(Objects::nonNull).distinct().toList();
    }

    /**
     * Что отдаётся модели при поиске шага. Если шаг назван, только его название: по словам группы из фразы она перечисляла все
     * шаги группы, а по числу («40») — все числовые шаги. Значение нужно, только когда шаг не назван.
     */
    static String searchText(Part part) {
        return part.getStepMention() != null ? "Шаг назван как: «" + part.getStepMention() + "»"
                : "Фраза пользователя: «" + part.getFragment() + "»" + (part.getValue() == null ? "" : "\nЗначение: «" + part.getValue() + "»");
    }

    /** Группа каталога, которую назвал пользователь; null — ни одна не подходит. */
    private Group namedGroup(String mention, Catalog catalog) {
        List<Group> groups = catalog.groups();
        List<String> aliases = new ArrayList<>();
        StringBuilder list = new StringBuilder();
        for (int i = 0; i < groups.size(); i++) {
            aliases.add("G" + (i + 1));
            list.append("- G").append(i + 1).append(": ").append(groups.get(i).getName()).append('\n');
        }
        String prompt = "Пользователь, называя шаг обследования, упомянул группу шагов. Определи, какую группу из списка "
                + "он назвал (слова могут стоять в другой форме или быть сокращены). Если ни одна не подходит — верни \""
                + Schemas.UNCLEAR + "\". Ничего не выдумывай.\n\nГруппы:\n" + list;
        List<String> values = new ArrayList<>(aliases);
        values.add(Schemas.UNCLEAR);
        Map<String, Object> args = llm.call(LlmCall.of(prompt, "Группа названа как: «" + mention + "»", Schemas.function(GROUP_FUNCTION,
                "Выбирает группу, которую назвал пользователь", Map.of("group", Schemas.oneOf(values, "Номер группы или unclear")), "group")));
        int index = aliases.indexOf(Args.text(args, "group"));
        return index < 0 ? null : groups.get(index);
    }

    /**
     * В списке все шаги хотя бы одной группы, где шагов не меньше {@link #WHOLE_GROUP_MIN_STEPS}: реальное название так не
     * совпадает (на практике модель возвращала все шаги группы и весь каталог).
     */
    private static boolean coversWholeGroup(List<Step> found, Catalog catalog) {
        Set<String> ids = found.stream().map(Step::getId).collect(Collectors.toSet());
        return catalog.groups().stream().anyMatch(g -> g.getSteps().size() >= WHOLE_GROUP_MIN_STEPS
                && g.getSteps().stream().allMatch(s -> ids.contains(s.getId())));
    }

    /** Шаги с тем же вопросом в других группах тоже похожие: сравниваются данные каталога, а не слова пользователя. */
    private static List<Step> withSameQuestion(List<Step> found, Catalog catalog) {
        Set<String> questions = found.stream().map(Step::getQuestion).collect(Collectors.toSet());
        List<Step> all = new ArrayList<>(found);
        catalog.steps().stream().filter(s -> questions.contains(s.getQuestion()) && !all.contains(s)).forEach(all::add);
        return all;
    }
}
