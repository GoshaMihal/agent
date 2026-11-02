package ru.sbrf.cpri.agent.domain.model;

/** Итог создания сессии: сессия создана либо задача не определена и нужно уточнение. */
public sealed interface CreateSessionResult permits CreatedSessionResult, UnclearSessionResult {
}
