package ru.sbrf.cpri.agent.service.client;

import org.springframework.web.multipart.MultipartFile;

/** Транскрибация аудио моделью. */
public interface SpeechClientService {

    String transcribe(MultipartFile audio);
}
