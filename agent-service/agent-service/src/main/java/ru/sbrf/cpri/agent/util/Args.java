package ru.sbrf.cpri.agent.util;

import java.util.List;
import java.util.Map;

/** Чтение аргументов, которые вернула модель. */
public final class Args {

    private Args() {
    }

    /** Текст без пробелов по краям; null, если значения нет или в нём нет ни букв, ни цифр. */
    public static String text(Map<String, Object> args, String key) {
        Object value = args.get(key);
        if (value == null) {
            return null;
        }
        String s = value.toString().trim();
        return s.codePoints().anyMatch(Character::isLetterOrDigit) ? s : null;
    }

    /**
     * Слова пользователя из поля ответа: как {@link #text}, но обрывок JSON ({@code { } [ ]}) вместо слов — это не слова,
     * а сбой модели, и поле считается не заполненным.
     */
    public static String plain(Map<String, Object> args, String key) {
        String s = text(args, key);
        return s == null || s.chars().anyMatch(c -> "{}[]".indexOf(c) >= 0) ? null : s;
    }

    public static boolean flag(Map<String, Object> args, String key) {
        return Boolean.TRUE.equals(args.get(key));
    }

    public static List<?> list(Map<String, Object> args, String key) {
        return args.get(key) instanceof List<?> list ? list : List.of();
    }

    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> objects(Map<String, Object> args, String key) {
        return list(args, key).stream().filter(Map.class::isInstance).map(o -> (Map<String, Object>) o).toList();
    }
}
