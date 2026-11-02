package ru.sbrf.cpri.agent.support;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import ru.sbrf.cpri.agent.domain.model.OptionView;
import ru.sbrf.cpri.agent.task.declarative.DeclarativeTaskFactory;
import ru.sbrf.cpri.agent.task.spi.ActionDefinition;
import ru.sbrf.cpri.agent.task.spi.ActionRequest;
import ru.sbrf.cpri.agent.task.spi.FieldDefinition;
import ru.sbrf.cpri.agent.task.spi.QuestionParam;
import ru.sbrf.cpri.agent.task.spi.QuestionSpec;
import ru.sbrf.cpri.agent.task.spi.StageSpec;
import ru.sbrf.cpri.agent.task.spi.TaskDefinition;
import ru.sbrf.cpri.agent.task.spi.TaskSpec;

/**
 * Тестовая типовая задача VISIT (вызов мастера), описанная только полями. Этап «address»: дом, затем квартира этого дома,
 * автозавершение. Этап «visit»: телефон и число комнат можно назвать заранее, время и комментарий — нет; мастер зависит
 * от времени; подтверждение, затем заявка в основной сервис.
 */
@TestConfiguration
public class DeclarativeTaskConfig {

    public static final String TASK_ID = "VISIT";
    public static final String FORM_TASK_ID = "FORM";

    @Bean
    public FakeHousing fakeHousing() {
        return new FakeHousing();
    }

    @Bean
    public FakeVisits fakeVisits() {
        return new FakeVisits();
    }

    @Bean
    public TaskDefinition visitTask(DeclarativeTaskFactory factory, FakeHousing housing, FakeVisits visits) {
        StageSpec address = StageSpec.builder().id("address").title("Адрес").description("пользователь называет дом и квартиру")
                .field(FieldDefinition.required("house", "дом").withOptions(values -> housing.houses()))
                .field(FieldDefinition.required("apartment", "квартира").dependingOn("house").withOptions(values -> housing.apartments(values.value("house"))))
                .build();
        ActionRequest create = new ActionRequest("create_visit", ctx -> {
            Map<String, Object> request = new LinkedHashMap<>();
            request.put("house", ctx.getValues().value("house"));
            request.put("apartment", ctx.getValues().value("apartment"));
            request.put("phone", ctx.getValues().value("phone"));
            request.put("time", ctx.getValues().value("time"));
            request.put("rooms", ctx.getValues().value("rooms"));
            request.put("master", ctx.getValues().value("master"));
            request.put("user", ctx.getUserId());
            return visits.create(request, ctx.getIdempotencyKey());
        });
        StageSpec visit = StageSpec.builder().id("visit").title("Визит").description("пользователь называет телефон, время визита и число комнат")
                .field(FieldDefinition.required("phone", "телефон").acceptedEarly())
                .field(FieldDefinition.required("time", "время визита").withOptions(values -> housing.slots()))
                .field(FieldDefinition.optional("rooms", "число комнат").asNumber().acceptedEarly())
                .field(FieldDefinition.optional("master", "мастер").dependingOn("time").acceptedEarly().withOptions(values -> housing.masters(values.value("time"))))
                .field(FieldDefinition.optional("comment", "комментарий"))
                .requiresConfirmation(true)
                .action(ActionDefinition.of("Заявка №{create_visit.id} создана: {house}, {apartment}, {time}, тел. {phone}", create))
                .build();
        TaskSpec spec = TaskSpec.builder().id(TASK_ID).title("Вызов мастера").description("вызвать мастера на дом: указать адрес, телефон и время визита")
                .serviceId("visits-service").stage(address).stage(visit)
                .question(QuestionSpec.builder().name("apartments").description("какие квартиры в моём доме")
                        .source(ctx -> housing.apartments(ctx.getValues().value("house")).stream().map(OptionView::getLabel).toList()).build())
                .question(QuestionSpec.builder().name("visit_status").description("на какое время назначена заявка с номером")
                        .param(new QuestionParam("number", "номер заявки")).source(ctx -> Map.of("number", ctx.getParams().get("number"), "status", "назначена")).build())
                .build();
        return factory.create(spec);
    }

    /** Две простые стадии: поле второго этапа можно назвать заранее, так что на втором этапе спрашивать нечего. */
    @Bean
    public TaskDefinition formTask(DeclarativeTaskFactory factory) {
        StageSpec first = StageSpec.builder().id("first").title("Первый").field(FieldDefinition.required("x", "первое значение")).build();
        StageSpec second = StageSpec.builder().id("second").title("Второй").field(FieldDefinition.required("y", "второе значение").acceptedEarly()).build();
        return factory.create(TaskSpec.builder().id(FORM_TASK_ID).title("Анкета").description("заполнить анкету из двух частей")
                .serviceId("forms-service").stage(first).stage(second).build());
    }
}
