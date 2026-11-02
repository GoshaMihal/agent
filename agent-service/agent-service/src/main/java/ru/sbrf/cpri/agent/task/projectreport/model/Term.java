package ru.sbrf.cpri.agent.task.projectreport.model;

import lombok.Value;

/**
 * Одно условие отчёта: значение, которое пользователь отнёс к ключу проектов. {@code keyName} — технический name ключа, по нему
 * project-service отдаёт значения; null — ключ определить не удалось. {@code guessed} — ключ угадан по значению, пользователь
 * его не называл.
 */
@Value
public class Term {

    String keyName;
    String keyLabel;
    String value;
    boolean guessed;

    public boolean hasKey() {
        return keyName != null;
    }
}
