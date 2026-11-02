package ru.sbrf.cpri.agent.task.inspection.llm;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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

/**
 * Делит реплику на части «шаг + значение»: structure_message, затем find_missed для того, что модель пропустила.
 * Шаг-разбиение (structure_split) использует результат как элементы цикла.
 */
@Component
@RequiredArgsConstructor
public class MessageStructurer {

    public static final String FUNCTION = "structure_message";
    public static final String MISSED_FUNCTION = "find_missed";

    private final LlmGateway llm;

    public List<Part> structure(String text, Catalog catalog) {
        List<Part> parts = new ArrayList<>(callStructure(text, catalog));
        List<String> missed = findMissed(text, parts);
        if (!missed.isEmpty()) {
            // Повторно выделенное (модель вернула как «пропущенное» уже учтённое) не добавляем.
            Set<String> known = parts.stream().map(Part::getFragment).collect(Collectors.toSet());
            Set<Part> same = parts.stream().map(MessageStructurer::meaning).collect(Collectors.toSet());
            callStructure(String.join("\n", missed), catalog).stream()
                    .filter(p -> !known.contains(p.getFragment()) && !same.contains(meaning(p))).forEach(parts::add);
        }
        return parts;
    }

    /** Часть без дословного фрагмента — то, что из неё будет разбираться дальше. */
    private static Part meaning(Part p) {
        return Part.of(null, p.getStepMention(), p.getGroupMention(), p.getValue(), p.isChangeExisting());
    }

    private List<Part> callStructure(String text, Catalog catalog) {
        Map<String, Object> item = Schemas.object(Map.of(
                "fragment", Schemas.string("Фрагмент сообщения дословно"),
                "step", Schemas.string("Как пользователь назвал шаг; пустая строка, если не назвал"),
                "group", Schemas.string("Как пользователь назвал группу, если назвал"),
                "value", Schemas.string("Значение словами пользователя; не указывай поле, если значение не названо"),
                "change_existing", Schemas.bool("Пользователь явно просит изменить уже внесённое значение")),
                "fragment", "step", "change_existing");
        Map<String, Object> args = llm.call(LlmCall.of(prompt(catalog), text, Schemas.function(FUNCTION,
                "Разбивает сообщение пользователя на части «шаг + значение»",
                Map.of("items", Schemas.array(item, "Части сообщения по порядку")), "items")));
        List<Part> parts = new ArrayList<>();
        for (Map<String, Object> i : Args.objects(args, "items")) {
            String fragment = Args.plain(i, "fragment");
            String step = Args.plain(i, "step");
            String value = Args.plain(i, "value");
            if (fragment == null && step == null && value == null) {
                continue;
            }
            parts.add(Part.of(fragment != null ? fragment : String.join(" ", nonNull(step, value)), step, Args.plain(i, "group"), value,
                    Args.flag(i, "change_existing")));
        }
        return parts;
    }

    private List<String> findMissed(String text, List<Part> parts) {
        String prompt = "Из сообщения пользователя уже выделили части «шаг + значение». Проверь, не пропущено ли "
                + "что-то: перечисли дословно фрагменты сообщения, в которых назван шаг обследования или его "
                + "значение, но которые не вошли ни в одну из выделенных частей. Если всё учтено — пустой список. "
                + "Ничего не выдумывай.";
        StringBuilder user = new StringBuilder("Сообщение: «").append(text).append("»\nВыделенные части:\n");
        parts.forEach(p -> user.append("- ").append(p.getFragment()).append('\n'));
        if (parts.isEmpty()) {
            user.append("(нет)\n");
        }
        Map<String, Object> args = llm.call(LlmCall.of(prompt, user.toString(), Schemas.function(MISSED_FUNCTION,
                "Находит пропущенные фрагменты сообщения",
                Map.of("missed", Schemas.array(Map.of("type", "string"), "Пропущенные фрагменты дословно")), "missed")));
        return Args.list(args, "missed").stream().map(String::valueOf).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    private static String prompt(Catalog catalog) {
        StringBuilder sb = new StringBuilder("Пользователь диктует значения шагов обследования — одним сообщением может назвать много шагов и "
                + "значений в произвольном порядке. Раздели сообщение на части: одна часть — один шаг и его "
                + "значение. Для каждой части верни:\n"
                + "- fragment — фрагмент сообщения дословно;\n"
                + "- step — как пользователь назвал шаг (его слова, без значения);\n"
                + "- group — как пользователь назвал группу, если назвал;\n"
                + "- value — значение словами пользователя (без названия шага); если значение не названо, поле не указывай;\n"
                + "- change_existing — true, только если пользователь явно просит изменить, исправить или "
                + "заменить уже внесённое значение.\n"
                + "Например, «толщина металла 9, стесненность есть» — две части: fragment «толщина металла 9», "
                + "step «толщина металла», value «9»; fragment «стесненность есть», step «стесненность», value «есть».\n"
                + "Группа — не значение: «тип покрытия козырька в демонтажных работах — металлочерепица» — step "
                + "«тип покрытия козырька», group «в демонтажных работах», value «металлочерепица».\n"
                + "Правила:\n"
                + "1. Верни ВСЕ части по порядку: если названо 10 значений — 10 частей, а не только первую.\n"
                + "2. Ничего не перефразируй и не додумывай: только слова пользователя. Если значение не "
                + "названо — не указывай value, если шаг не назван — оставь step пустым. Никаких заглушек вроде "
                + "\"не указано\".\n"
                + "3. Не решай, к какому шагу из списка относится часть, — это сделает следующий этап. "
                + "Список ниже — только чтобы понимать, что считается отдельным шагом.\n"
                + "\nГруппы и шаги обследования:\n");
        for (Group group : catalog.groups()) {
            sb.append("Группа «").append(group.getName()).append("»:\n");
            group.getSteps().stream().map(Step::getQuestion).distinct().forEach(q -> sb.append("- ").append(q).append('\n'));
        }
        return sb.toString();
    }

    private static List<String> nonNull(String... values) {
        List<String> out = new ArrayList<>();
        for (String v : values) {
            if (v != null) {
                out.add(v);
            }
        }
        return out;
    }
}
