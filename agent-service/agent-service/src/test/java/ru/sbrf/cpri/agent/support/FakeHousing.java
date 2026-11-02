package ru.sbrf.cpri.agent.support;

import java.util.List;
import java.util.Map;
import ru.sbrf.cpri.agent.domain.model.OptionView;

/** Справочники основного сервиса «дом → квартира, время визита, мастер на время» в памяти. */
public class FakeHousing {

    private static final Map<String, List<String>> APARTMENTS = Map.of("h12", List.of("1", "2", "5"), "h14", List.of("7", "8"));
    private static final Map<String, List<String>> MASTERS = Map.of("s10", List.of("Иван", "Пётр"), "s14", List.of("Мария"));

    public List<OptionView> houses() {
        return List.of(new OptionView("h12", "Ленина, 12"), new OptionView("h14", "Мира, 14"));
    }

    public List<OptionView> apartments(String houseId) {
        return APARTMENTS.getOrDefault(houseId, List.of()).stream().map(n -> new OptionView(houseId + "-" + n, "кв. " + n)).toList();
    }

    public List<OptionView> slots() {
        return List.of(new OptionView("s10", "10:00"), new OptionView("s14", "14:00"));
    }

    public List<OptionView> masters(String slotId) {
        return MASTERS.getOrDefault(slotId, List.of()).stream().map(n -> new OptionView("m-" + n, n)).toList();
    }
}
