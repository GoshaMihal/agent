package ru.sbrf.cpri.agent.task.declarative;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.sbrf.cpri.agent.task.spi.ActionDefinition;
import ru.sbrf.cpri.agent.task.spi.ActionRequest;
import ru.sbrf.cpri.agent.task.spi.FieldDefinition;
import ru.sbrf.cpri.agent.task.spi.QuestionSpec;
import ru.sbrf.cpri.agent.task.spi.StageSpec;
import ru.sbrf.cpri.agent.task.spi.TaskSpec;

/** Описание задачи проверяется при создании: ошибка в нём не должна дожить до диалога с пользователем. */
class TaskSpecValidatorTest {

    private static StageSpec.StageSpecBuilder stage(String id, FieldDefinition... fields) {
        return StageSpec.builder().id(id).title("Этап " + id).fields(List.of(fields));
    }

    private static TaskSpec.TaskSpecBuilder task(StageSpec... stages) {
        return TaskSpec.builder().id("T").title("Задача").description("описание").serviceId("svc").stages(List.of(stages));
    }

    private static void rejects(TaskSpec spec, String message) {
        assertThatThrownBy(() -> TaskSpecValidator.validate(spec)).isInstanceOf(IllegalStateException.class).hasMessageContaining(message);
    }

    @Test
    void correctSpecIsAccepted() {
        TaskSpec spec = task(
                stage("a", FieldDefinition.required("house", "дом"), FieldDefinition.required("flat", "квартира").dependingOn("house")).build(),
                stage("b", FieldDefinition.required("phone", "телефон").acceptedEarly().dependingOn("house"))
                        .action(ActionDefinition.of("Заявка {send.id}: {house}, {phone}", new ActionRequest("send", ctx -> Map.of("id", 1)))).build())
                .question(QuestionSpec.builder().name("q").description("вопрос").build()).build();

        assertThatCode(() -> TaskSpecValidator.validate(spec)).doesNotThrowAnyException();
    }

    @Test
    void taskWithoutStagesIsRejected() {
        rejects(task().build(), "нет этапов");
    }

    @Test
    void taskNeedsIdTitleAndService() {
        rejects(task(stage("a").build()).id(" ").build(), "идентификатор");
        rejects(task(stage("a").build()).title(null).build(), "названия");
        rejects(task(stage("a").build()).serviceId("").build(), "serviceId");
    }

    @Test
    void duplicateStageIdsAreRejected() {
        rejects(task(stage("a").build(), stage("a").build()).build(), "этап a описан дважды");
    }

    @Test
    void duplicateFieldNamesAreRejectedAcrossStages() {
        rejects(task(stage("a", FieldDefinition.required("house", "дом")).build(), stage("b", FieldDefinition.optional("house", "дом ещё раз")).build()).build(),
                "поле house описано дважды");
    }

    @Test
    void dependencyOnUnknownFieldIsRejected() {
        rejects(task(stage("a", FieldDefinition.required("flat", "квартира").dependingOn("house")).build()).build(), "зависит от неизвестного поля house");
    }

    @Test
    void dependencyOnALaterStageIsRejected() {
        rejects(task(stage("a", FieldDefinition.required("flat", "квартира").dependingOn("house")).build(),
                stage("b", FieldDefinition.required("house", "дом")).build()).build(), "зависит от поля house более позднего этапа");
    }

    @Test
    void cyclicDependenciesAreRejected() {
        rejects(task(stage("a", FieldDefinition.required("x", "x").dependingOn("y"), FieldDefinition.required("y", "y").dependingOn("x")).build()).build(),
                "циклическая зависимость");
        rejects(task(stage("a", FieldDefinition.required("x", "x").dependingOn("x")).build()).build(), "циклическая зависимость");
    }

    @Test
    void requiredFieldMayNotDependOnAnOptionalOne() {
        rejects(task(stage("a", FieldDefinition.optional("house", "дом"), FieldDefinition.required("flat", "квартира").dependingOn("house")).build()).build(),
                "обязательное поле flat зависит от необязательного house");
    }

    @Test
    void acceptEarlyOnTheFirstStageIsRejected() {
        rejects(task(stage("a", FieldDefinition.required("house", "дом").acceptedEarly()).build()).build(), "acceptEarly");
    }

    @Test
    void duplicateRequestNamesAreRejected() {
        ActionRequest request = new ActionRequest("send", ctx -> Map.of());
        rejects(task(stage("a").action(ActionDefinition.of("готово", request, request)).build()).build(), "запрос send описан дважды");
    }

    @Test
    void resultTemplateMayUseOnlyFieldsAndRequestResults() {
        ActionRequest send = new ActionRequest("send", ctx -> Map.of());
        rejects(task(stage("a", FieldDefinition.required("house", "дом")).action(ActionDefinition.of("{nope}", send)).build()).build(), "{nope}");
        rejects(task(stage("a", FieldDefinition.required("house", "дом")).action(ActionDefinition.of("{other.id}", send)).build()).build(), "{other.id}");
        assertThatCode(() -> TaskSpecValidator.validate(task(stage("a", FieldDefinition.required("house", "дом"))
                .action(ActionDefinition.of("{house} {send.id}", send)).build()).build())).doesNotThrowAnyException();
    }

    @Test
    void confirmationTemplateMayUseOnlyFields() {
        rejects(task(stage("a", FieldDefinition.required("house", "дом")).requiresConfirmation(true).confirmationTemplate("{nope}").build()).build(), "{nope}");
    }

    @Test
    void duplicateQuestionNamesAreRejected() {
        QuestionSpec question = QuestionSpec.builder().name("q").description("вопрос").build();
        rejects(task(stage("a").build()).question(question).question(question).build(), "вопрос q описан дважды");
    }
}
