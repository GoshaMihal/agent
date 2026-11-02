package ru.sbrf.cpri.agent.task.declarative;

import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import ru.sbrf.cpri.agent.task.spi.CollectedValues;
import ru.sbrf.cpri.agent.task.spi.FieldDefinition;
import ru.sbrf.cpri.agent.task.spi.StageSpec;
import ru.sbrf.cpri.agent.util.Templates;

/** Тексты ответов типовых задач. Данные в них только из описания задачи и собранных значений. */
@Component
public class DeclarativeTexts {

    /** После стольких безуспешных кругов уточнение предлагает пропустить пункт (как в обследовании). */
    static final int SKIP_HINT_AFTER_ATTEMPTS = 2;

    String ask(FieldDefinition field) {
        return (field.hasOptions() ? "Выберите: " : "Укажите: ") + field.getDescription() + ".";
    }

    String recorded(List<RecordedValue> values) {
        return "Записал: " + values.stream().map(v -> v.getFieldDescription() + " — " + v.getLabel()
                + (v.isEarly() ? " (для этапа «" + v.getStageTitle() + "»)" : "")).collect(Collectors.joining("; ")) + ".";
    }

    String deferred(FieldDefinition field, String raw, List<FieldDefinition> waitingFor) {
        return "«" + raw + "» для поля «" + field.getDescription() + "» проверю, когда укажете: "
                + waitingFor.stream().map(FieldDefinition::getDescription).collect(Collectors.joining(", ")) + ".";
    }

    String pendingRejected(FieldDefinition field, String raw) {
        return "Значение «" + raw + "» не подошло для поля «" + field.getDescription() + "» — введите его снова.";
    }

    String nothingRecognized() {
        return "Не нашёл в сообщении данных для заполнения.";
    }

    String confirmation(StageSpec stage, CollectedValues values) {
        String body = stage.getConfirmationTemplate() == null ? "Данные этапа «" + titleOf(stage) + "»: " + summary(stage, values) + "."
                : Templates.render(stage.getConfirmationTemplate(), values::label);
        return body + " Выполнить? Напишите «да» или поправьте данные.";
    }

    /** «описание — значение» по заполненным полям этапа, через «;». */
    String summary(StageSpec stage, CollectedValues values) {
        return stage.getFields().stream().filter(f -> values.has(f.getName())).map(f -> f.getDescription() + " — " + values.label(f.getName()))
                .collect(Collectors.joining("; "));
    }

    String exitBlocked(List<FieldDefinition> missing) {
        return "Сначала нужно указать: " + missing.stream().map(FieldDefinition::getDescription).collect(Collectors.joining(", ")) + ".";
    }

    String taskExitBlocked(StageSpec stage) {
        return "Задачу можно завершить на последнем этапе. Сейчас идёт этап «" + titleOf(stage) + "»: завершите его или скажите, что поправить.";
    }

    String answerClarificationFirst() {
        return "Сначала ответьте на вопрос или напишите «пропустить».";
    }

    String notFound(FieldDefinition field, String raw, int attempts) {
        return "Не нашёл «" + raw + "» среди вариантов поля «" + field.getDescription() + "». Выберите из списка." + skipHint(attempts);
    }

    String unfit(FieldDefinition field, String raw, int attempts) {
        return "Для поля «" + field.getDescription() + "» нужно число. «" + raw + "» — не число. Назовите значение ещё раз." + skipHint(attempts);
    }

    private static String skipHint(int attempts) {
        return attempts >= SKIP_HINT_AFTER_ATTEMPTS ? " Этот пункт можно пропустить — напишите «пропустить»." : "";
    }

    String declined() {
        return "Хорошо, продолжаем. Что поправить?";
    }

    String stageDone(StageSpec stage) {
        return "Этап «" + titleOf(stage) + "» завершён.";
    }

    String nextStage(StageSpec stage) {
        return "Дальше — этап «" + titleOf(stage) + "».";
    }

    String alreadyKnown(StageSpec stage, CollectedValues values) {
        return "Уже введено: " + summary(stage, values) + ".";
    }

    String nextStageReady(StageSpec stage) {
        return "Все данные этапа «" + titleOf(stage) + "» уже введены. Напишите «дальше» или поправьте данные.";
    }

    String requestRejected(String reason) {
        return "Не удалось выполнить: " + reason + ". Данные сохранены: можно поправить их и подтвердить снова.";
    }

    String noAnswer() {
        return "Не смог подготовить ответ на вопрос.";
    }

    String unexpected() {
        return "Не получилось обработать сообщение, повторите, пожалуйста.";
    }

    static String titleOf(StageSpec stage) {
        return stage.getTitle() == null || stage.getTitle().isBlank() ? stage.getId() : stage.getTitle();
    }
}
