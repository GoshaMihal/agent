package ru.sbrf.cpri.agent.task.inspection.steps;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.inspection.InspectionStep;
import ru.sbrf.cpri.agent.task.inspection.InspectionSteps;
import ru.sbrf.cpri.agent.task.inspection.llm.StepMatcher;
import ru.sbrf.cpri.agent.task.inspection.llm.StepSuggester;
import ru.sbrf.cpri.agent.task.inspection.llm.ValueMatcher;
import ru.sbrf.cpri.agent.task.inspection.model.Catalog;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionState;
import ru.sbrf.cpri.agent.task.inspection.model.Part;
import ru.sbrf.cpri.agent.task.inspection.model.Step;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/**
 * Какой шаг каталога имел в виду пользователь. Единственный кандидат — готов; несколько — выбирают значение и то, какие шаги
 * уже заполнены. Не нашли или не удалось выбрать — негативный исход, и ветвь уточнит у пользователя; если точного шага нет,
 * но есть похожие (опечатки, ошибки распознавания речи), они приходят в исходе как кандидаты.
 */
@Component
@RequiredArgsConstructor
public class ResolveStepStep implements InspectionStep {

    private final StepMatcher stepMatcher;
    private final StepSuggester stepSuggester;
    private final ValueMatcher valueMatcher;

    @Override
    public String name() {
        return InspectionSteps.RESOLVE_STEP;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        Part part = Part.fromPayload(ctx.getItem());
        if (part.getStepId() != null) {
            return StepOutcome.ok(Map.of("stepId", part.getStepId()));
        }
        InspectionState state = new InspectionState(ctx.getState());
        Catalog catalog = state.catalog();
        Map<String, String> filled = state.filled();
        List<Step> candidates = stepMatcher.candidates(part, catalog);
        if (candidates.isEmpty()) {
            return notFound(part, catalog);
        }
        if (candidates.size() == 1) {
            return StepOutcome.ok(Map.of("stepId", candidates.get(0).getId()));
        }
        // Похожих шагов несколько: решают значение и то, какие шаги уже заполнены.
        Map<String, String> fits = valueMatcher.match(part.getValue(), candidates);
        List<Step> fitting = candidates.stream().filter(c -> fits.containsKey(c.getId())).toList();
        Step chosen = preferred(fitting, part.isChangeExisting(), filled);
        if (chosen != null) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("stepId", chosen.getId());
            data.put("value", fits.get(chosen.getId()));
            return StepOutcome.ok(data);
        }
        List<Step> offer = offerable(fitting.isEmpty() ? candidates : fitting, part.isChangeExisting(), filled);
        if (offer.size() == 1) {
            return StepOutcome.ok(Map.of("stepId", offer.get(0).getId()));
        }
        return StepOutcome.negative(InspectionSteps.STEP_AMBIGUOUS, Map.of("candidates", offer.stream().map(Step::getId).toList()));
    }

    /**
     * Точного шага нет. Опечатки и ошибки распознавания речи — не повод отказывать: похожие шаги уходят в негативный исход,
     * и ветвь предложит их пользователю. Ничего похожего — шаг просто не найден.
     */
    private StepOutcome notFound(Part part, Catalog catalog) {
        List<Step> similar = stepSuggester.suggest(part, catalog);
        if (similar.isEmpty()) {
            return StepOutcome.negative(InspectionSteps.STEP_NOT_FOUND);
        }
        return StepOutcome.negative(InspectionSteps.STEP_NOT_FOUND, Map.of("candidates", similar.stream().map(Step::getId).toList()));
    }

    /** Без явной просьбы изменить значение заполненные шаги не предлагаются, если среди похожих есть незаполненные. */
    static List<Step> offerable(List<Step> steps, boolean changeExisting, Map<String, String> filled) {
        if (changeExisting) {
            return steps;
        }
        List<Step> unfilled = steps.stream().filter(s -> !filled.containsKey(s.getId())).toList();
        return unfilled.isEmpty() ? steps : unfilled;
    }

    /** Из шагов, к которым подходит значение, в приоритете незаполненный (при явной просьбе изменить — заполненный). */
    static Step preferred(List<Step> fitting, boolean changeExisting, Map<String, String> filled) {
        if (fitting.size() == 1) {
            return fitting.get(0);
        }
        List<Step> preferred = fitting.stream().filter(s -> filled.containsKey(s.getId()) == changeExisting).toList();
        return preferred.size() == 1 ? preferred.get(0) : null;
    }
}
