package ru.sbrf.cpri.agent.util;

/** Пользователь текущего потока: заполняется перехватчиком запроса и потребителем команд, читается аудитом и Feign. */
public final class CurrentUser {

    private static final ThreadLocal<String> HOLDER = new ThreadLocal<>();

    private CurrentUser() {
    }

    public static void set(String employeeNumber) {
        HOLDER.set(employeeNumber);
    }

    public static String get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
