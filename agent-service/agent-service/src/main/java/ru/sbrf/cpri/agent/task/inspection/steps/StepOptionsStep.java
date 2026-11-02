package ru.sbrf.cpri.agent.task.inspection.steps;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.inspection.ClarificationKinds;
import ru.sbrf.cpri.agent.task.inspection.InspectionStep;
import ru.sbrf.cpri.agent.task.inspection.InspectionSteps;
import ru.sbrf.cpri.agent.task.inspection.InspectionTexts;
import ru.sbrf.cpri.agent.task.inspection.llm.AskedStepExtractor;
import ru.sbrf.cpri.agent.task.inspection.llm.StepMatcher;
import ru.sbrf.cpri.agent.task.inspection.model.Catalog;
import ru.sbrf.cpri.agent.task.inspection.model.InspectionState;
import ru.sbrf.cpri.agent.task.inspection.model.Part;
import ru.sbrf.cpri.agent.task.inspection.model.Step;
import ru.sbrf.cpri.agent.task.spi.StepContext;
import ru.sbrf.cpri.agent.task.spi.StepOutcome;

/**
 * Ответ на вопрос «какие варианты у шага»: находит названный шаг и говорит, что на него можно ответить. Только читает каталог,
 * ничего не записывает и состояние не меняет.
 */
@Component
@RequiredArgsConstructor
public class StepOptionsStep implements InspectionStep {

    /** Сколько похожих шагов описывать в одном ответе; больше — пользователь всё равно уточнит шаг. */
    static final int MAX_STEPS = 5;

    private final AskedStepExtractor extractor;
    private final StepMatcher stepMatcher;
    private final InspectionTexts texts;

    @Override
    public String name() {
        return InspectionSteps.STEP_OPTIONS;
    }

    @Override
    public StepOutcome execute(StepContext ctx) {
        Catalog catalog = new InspectionState(ctx.getState()).catalog();
        if (catalog.groups().isEmpty()) {
            return reply(texts.selectFirst());
        }
        Optional<Part> asked = extractor.extract(ctx.getText(), catalog);
        if (asked.isEmpty()) {
            return reply(texts.nameTheStepToAskAbout());
        }
        Part part = asked.get();
        List<Step> candidates = stepMatcher.candidates(part, catalog);
        if (candidates.isEmpty()) {
            return reply(texts.question(ClarificationKinds.CHOOSE_STEP, part, null, List.of(), Map.of()));
        }
        return reply(candidates.stream().limit(MAX_STEPS).map(texts::answerHint).collect(Collectors.joining("\n")));
    }

    private static StepOutcome reply(String text) {
        return StepOutcome.ok(Map.of("reply", text));
    }
}
