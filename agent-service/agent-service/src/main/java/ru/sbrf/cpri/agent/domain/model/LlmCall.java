package ru.sbrf.cpri.agent.domain.model;

import lombok.Value;

/** Запрос к модели: промпт, текст пользователя и функция, которую модель обязана вызвать. */
@Value
public class LlmCall {

    String systemPrompt;
    String userText;
    FunctionSpec function;
    boolean matching;

    public static LlmCall of(String systemPrompt, String userText, FunctionSpec function) {
        return new LlmCall(systemPrompt, userText, function, false);
    }

    /** Для сопоставления названий по длинным спискам используется отдельная, более сильная модель. */
    public static LlmCall matching(String systemPrompt, String userText, FunctionSpec function) {
        return new LlmCall(systemPrompt, userText, function, true);
    }
}
