package ru.sbrf.cpri.agent.task.inspection.llm;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.client.dto.InspectionSummaryDto;
import ru.sbrf.cpri.agent.domain.model.LlmCall;
import ru.sbrf.cpri.agent.service.client.LlmGateway;
import ru.sbrf.cpri.agent.util.Args;
import ru.sbrf.cpri.agent.util.Schemas;

/** Какое обследование назвал пользователь: форсированная функция select_inspection. */
@Component
@RequiredArgsConstructor
public class InspectionMatcher {

    public static final String FUNCTION = "select_inspection";

    private final LlmGateway llm;

    public Optional<InspectionSummaryDto> match(String userText, List<InspectionSummaryDto> inspections) {
        StringBuilder prompt = new StringBuilder("Пользователь начинает обследование, называя его по имени. "
                + "Существующие обследования (номер / \"название\" (сценарий)):\n");
        List<String> aliases = new ArrayList<>();
        for (int i = 0; i < inspections.size(); i++) {
            String alias = "I" + (i + 1);
            aliases.add(alias);
            InspectionSummaryDto inspection = inspections.get(i);
            prompt.append("- ").append(alias).append(" / \"").append(inspection.getName()).append("\" (")
                    .append(inspection.getNameScenario()).append(")\n");
        }
        prompt.append("Определи, какое обследование назвал пользователь. Если по его словам это понять нельзя "
                + "или он не называет обследование — верни \"").append(Schemas.UNCLEAR).append("\". Ничего не выдумывай.");
        List<String> values = new ArrayList<>(aliases);
        values.add(Schemas.UNCLEAR);
        Map<String, Object> args = llm.call(LlmCall.of(prompt.toString(), userText, Schemas.function(FUNCTION,
                "Выбирает обследование, которое назвал пользователь",
                Map.of("inspection", Schemas.oneOf(values, "Номер обследования или unclear")), "inspection")));
        int index = aliases.indexOf(Args.text(args, "inspection"));
        return index < 0 ? Optional.empty() : Optional.of(inspections.get(index));
    }
}
