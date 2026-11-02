package ru.sbrf.cpri.agent.api.controller;

/**
 * Заголовки, по которым сервис узнаёт пользователя. В stack.md это {@code JwtService.EMPLOYEE_NUMBER} из корпоративного
 * родительского POM; его в этом репозитории нет, поэтому имя заголовка задано здесь.
 */
public final class AuthHeaders {

    /** Табельный номер пользователя (userId сессии). */
    public static final String EMPLOYEE_NUMBER = "X-Employee-Number";

    private AuthHeaders() {
    }
}
