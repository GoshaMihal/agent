package ru.sbrf.cpri.agent.task.spi;

import java.util.List;
import java.util.Set;
import ru.sbrf.cpri.agent.enums.Scope;

/** Задача домена: попадает в реестр и в выбор задачи при создании сессии. */
public interface TaskDefinition {

    /** Техническое имя, например FILL_INSPECTION. */
    String id();

    String title();

    /** Описание для модели: по нему распознаётся намерение пользователя. */
    String description();

    /** Основной микросервис, в который ходят шаги задачи. */
    String serviceId();

    /** Этапы по порядку. Один этап — бесконечная задача без подтверждения. */
    List<StageDefinition> stages();

    /** Все функции шагов задачи, включая шаги цикла, вопросов и выполнения. */
    List<StepFunction> steps();

    /** Список вопросов задачи: один на всю задачу, не по этапам. */
    default List<QuestionDefinition> questions() {
        return List.of();
    }

    /** Какие намерения завершения доступны: «завершить этап», «завершить задачу» или оба. */
    default Set<Scope> finishIntents() {
        return Set.of(Scope.TASK);
    }

    /** Разбор ответов на уточнения; нужен задачам с циклом по элементам. */
    default ClarificationHandler clarification() {
        return null;
    }
}
