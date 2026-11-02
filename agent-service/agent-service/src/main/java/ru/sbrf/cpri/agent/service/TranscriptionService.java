package ru.sbrf.cpri.agent.service;

import org.springframework.web.multipart.MultipartFile;

/** Аудио в текст: без состояния, к сессии не привязано. */
public interface TranscriptionService {

    String transcribe(MultipartFile audio);
}
