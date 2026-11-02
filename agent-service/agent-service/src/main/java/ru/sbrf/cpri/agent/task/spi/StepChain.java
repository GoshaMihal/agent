package ru.sbrf.cpri.agent.task.spi;

import java.util.Arrays;
import java.util.List;
import lombok.Value;

/** Упорядоченная цепочка имён шагов. Имя {@link #LOOP} в цепочке сообщения означает «обработать элементы цикла». */
@Value
public class StepChain {

    public static final String LOOP = "@loop";
    public static final StepChain EMPTY = new StepChain(List.of());

    List<String> steps;

    public StepChain(List<String> steps) {
        this.steps = List.copyOf(steps);
    }

    public static StepChain of(String... steps) {
        return new StepChain(Arrays.asList(steps));
    }
}
