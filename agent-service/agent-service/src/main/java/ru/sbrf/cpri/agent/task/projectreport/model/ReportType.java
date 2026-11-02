package ru.sbrf.cpri.agent.task.projectreport.model;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import lombok.Getter;

/**
 * Тип отчёта: набор условий, по которому project-service считает сводку. {@code code} уходит в запрос как есть, {@code label} видит
 * пользователь, {@code hints} — слова, которыми тип называют в разговоре (подсказка модели, не словарь для кода).
 */
@Getter
public enum ReportType {

    PEREFORMAT("PEREFORMAT", "Объекты переформатирования", "переформатирование, реформат"),
    KASSOVO_INKASSATORSKIE("KASSOVO-INKASSATORSKIE", "Кассово-инкассаторские центры", "КИЦ, ККЦ, кассовые центры, инкассация, кассово-инкассаторские"),
    RENOVACIY("RENOVACIY", "Объекты реновации", "реновация, обновление"),
    PROCHIE("PROCHIE", "Прочие объекты", "прочие, остальные, другие");

    private final String code;
    private final String label;
    private final String hints;

    ReportType(String code, String label, String hints) {
        this.code = code;
        this.label = label;
        this.hints = hints;
    }

    /** Тип по коду или по названию: без учёта регистра и «ё», код с дефисом или подчёркиванием. Синонимы не разбираются. */
    public static Optional<ReportType> fromText(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        String wanted = normalize(text);
        return Arrays.stream(values()).filter(type -> normalize(type.code).equals(wanted) || normalize(type.label).equals(wanted)).findFirst();
    }

    private static String normalize(String text) {
        return text.trim().toLowerCase(Locale.ROOT).replace('ё', 'е').replace('_', '-').replaceAll("\\s+", " ");
    }
}
