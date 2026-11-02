package ru.sbrf.cpri.agent.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.sbrf.cpri.agent.exceptions.BadRequestException;
import ru.sbrf.cpri.agent.service.FileAnalysisService;
import ru.sbrf.cpri.agent.service.client.FileAnalysisClientService;

@Service
@RequiredArgsConstructor
public class FileAnalysisServiceImpl implements FileAnalysisService {

    private final FileAnalysisClientService files;

    @Override
    public String analyze(MultipartFile file, String prompt) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Файл пуст");
        }
        if (prompt == null || prompt.isBlank()) {
            throw new BadRequestException("Не указано, что сделать с файлом");
        }
        return files.analyze(file, prompt);
    }
}
