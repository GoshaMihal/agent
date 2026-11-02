package ru.sbrf.cpri.agent.service.client;

import org.springframework.web.multipart.MultipartFile;

/** Анализ файла моделью по промпту пользователя. */
public interface FileAnalysisClientService {

    String analyze(MultipartFile file, String prompt);
}
