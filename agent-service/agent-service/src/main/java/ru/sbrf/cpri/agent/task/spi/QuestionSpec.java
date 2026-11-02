package ru.sbrf.cpri.agent.task.spi;

import java.util.List;
import lombok.Builder;
import lombok.Singular;
import lombok.Value;

/**
 * Типовой вопрос по задаче. По описанию модель понимает, что задан именно он; {@code params} модель достаёт из текста;
 * {@code source} (необязательный) отдаёт данные, иначе ответ строится из собранных значений. Вопрос только читает.
 */
@Value
@Builder
public class QuestionSpec {

    String name;
    String description;
    @Singular
    List<QuestionParam> params;
    QuestionSource source;
}
