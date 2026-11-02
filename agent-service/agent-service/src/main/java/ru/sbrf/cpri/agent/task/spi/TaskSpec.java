package ru.sbrf.cpri.agent.task.spi;

import java.util.List;
import lombok.Builder;
import lombok.Singular;
import lombok.Value;

/** Описание типовой задачи: попадает в реестр как обычная задача, остальное делает общий движок. */
@Value
@Builder
public class TaskSpec {

    String id;
    String title;
    String description;
    String serviceId;
    @Singular
    List<StageSpec> stages;
    @Singular
    List<QuestionSpec> questions;
}
