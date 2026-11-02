package ru.sbrf.cpri.agent.task.projectreport.llm;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Назвал ли пользователь ключ в сообщении: в тексте есть слово из подписи ключа («город», «улицу», «ТБ») в любой форме. Решает код,
 * а не модель: на пометку «ключ угадан» от модели полагаться нельзя, на практике она ставила её невпопад в обе стороны.
 */
final class KeyMention {

    private static final Pattern NOT_A_WORD = Pattern.compile("[^\\p{L}\\p{N}]+");
    /** Слово подписи узнаётся по началу слова без последней буквы (окончание меняется), но окончание не длиннее этого. */
    private static final int MAX_ENDING = 3;
    private static final int STEM_FROM_LENGTH = 5;

    private KeyMention() {
    }

    static boolean isNamed(String label, String message) {
        if (label == null || message == null) {
            return false;
        }
        return words(message).stream().anyMatch(word -> isLabelWord(label, word));
    }

    /**
     * Модель иногда оставляет название ключа в значении («ТБ 54» вместо «54»): оно срезается с начала, вместе с тире и двоеточиями.
     * Если после среза ничего не остаётся, значение не трогается.
     */
    static String withoutLeadingKeyName(String label, String value) {
        if (label == null) {
            return value;
        }
        String[] parts = value.trim().split("\\s+");
        int from = 0;
        while (from < parts.length - 1 && (letters(parts[from]).isEmpty() || isLabelWord(label, letters(parts[from])))) {
            from++;
        }
        return from == 0 ? value : String.join(" ", Arrays.copyOfRange(parts, from, parts.length));
    }

    private static boolean isLabelWord(String label, String word) {
        return words(label).stream().anyMatch(labelWord -> {
            String stem = labelWord.length() >= STEM_FROM_LENGTH ? labelWord.substring(0, labelWord.length() - 1) : labelWord;
            return word.startsWith(stem) && word.length() <= labelWord.length() + MAX_ENDING;
        });
    }

    private static String letters(String token) {
        return NOT_A_WORD.matcher(token.toLowerCase(Locale.ROOT).replace('ё', 'е')).replaceAll("");
    }

    private static List<String> words(String text) {
        return Arrays.stream(NOT_A_WORD.split(text.toLowerCase(Locale.ROOT).replace('ё', 'е'))).filter(w -> w.length() >= 2).toList();
    }
}
