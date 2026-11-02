package ru.sbrf.cpri.agent.service;

import org.springframework.web.multipart.MultipartFile;

/** Анализ файла по промпту пользователя: без состояния, к сессии не привязан. */
public interface FileAnalysisService {

    String analyze(MultipartFile file, String prompt);
}
