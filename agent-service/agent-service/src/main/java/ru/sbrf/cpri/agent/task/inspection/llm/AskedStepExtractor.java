package ru.sbrf.cpri.agent.task.inspection.llm;

import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.domain.model.LlmCall;
import ru.sbrf.cpri.agent.service.client.LlmGateway;
import ru.sbrf.cpri.agent.task.inspection.model.Catalog;
import ru.sbrf.cpri.agent.task.inspection.model.Group;
import ru.sbrf.cpri.agent.task.inspection.model.Part;
import ru.sbrf.cpri.agent.task.inspection.model.Step;
import ru.sbrf.cpri.agent.util.Args;
import ru.sbrf.cpri.agent.util.Schemas;

/**
 * Какой шаг имеет в виду пользователь, когда спрашивает о нём («какие бывают состояния кровли?»): extract_asked_step.
 * Отдельная простая функция, а не разбор диктовки: в вопросе нет значения, и модель, которой нечем заполнить обязательные поля,
 * возвращает в них мусор. Здесь обязательных полей нет.
 */
@Component
@RequiredArgsConstructor
public class AskedStepExtractor {

    public static final String FUNCTION = "extract_asked_step";

    private final LlmGateway llm;

    /** Шаг (и группа), названные в вопросе, словами пользователя; пусто, если шаг не назван. К шагу каталога он привязывается дальше. */
    public Optional<Part> extract(String question, Catalog catalog) {
        Map<String, Object> args = llm.call(LlmCall.of(prompt(catalog), question, Schemas.function(FUNCTION,
                "Определяет шаг обследования, о котором спрашивает пользователь",
                Map.of("step", Schemas.string("Как пользователь назвал шаг, его словами, без вопросительных слов; не указывай, если шаг не назван"),
                        "group", Schemas.string("Как пользователь назвал группу, если назвал; иначе не указывай")))));
        String step = Args.plain(args, "step");
        return step == null ? Optional.empty() : Optional.of(Part.of(question, step, Args.plain(args, "group"), null, false));
    }

    private static String prompt(Catalog catalog) {
        StringBuilder sb = new StringBuilder("Пользователь спрашивает о шаге обследования: какие у него варианты ответа или что в нём указывать. "
                + "Определи, о каком шаге речь: верни step — как пользователь назвал шаг (его слова, без вопросительных слов вроде "
                + "«какие бывают»), и group — если он назвал группу. Если шаг не назван — не указывай step. Ничего не выдумывай. "
                + "Не выбирай шаг из списка — это сделает следующий этап; список нужен только, чтобы понимать, что считается шагом.\n"
                + "\nГруппы и шаги обследования:\n");
        for (Group group : catalog.groups()) {
            sb.append("Группа «").append(group.getName()).append("»:\n");
            group.getSteps().stream().map(Step::getQuestion).distinct().forEach(q -> sb.append("- ").append(q).append('\n'));
        }
        return sb.toString();
    }
}
