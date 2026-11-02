package ru.sbrf.cpri.agent.domain.model;

import java.util.Map;
import lombok.Value;

/** Описание принудительной функции модели: имя, назначение и схема параметров. */
@Value
public class FunctionSpec {

    String name;
    String description;
    Map<String, Object> parameters;
}
