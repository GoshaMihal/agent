package ru.sbrf.cpri.agent.util;

import java.math.BigDecimal;
import java.util.Optional;

/** Разбор чисел из слов пользователя и ответов модели. */
public final class Numbers {

    private Numbers() {
    }

    /** Число в каноническом виде ("12,50" → "12.5"), если текст — это число цифрами. */
    public static Optional<String> parse(Object text) {
        if (text == null) {
            return Optional.empty();
        }
        try {
            BigDecimal number = new BigDecimal(text.toString().trim().replace(',', '.'));
            return Optional.of(number.stripTrailingZeros().toPlainString());
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
