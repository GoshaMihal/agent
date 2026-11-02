package ru.sbrf.cpri.agent.api.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import ru.sbrf.cpri.agent.api.dto.AnalyzeFileResponseDto;

/** Анализ файла по промпту пользователя: без состояния, к сессии не привязан. */
@Tag(name = "Файлы")
@RequestMapping("/api/v2/files")
public interface FileAnalysisController {

    @Operation(summary = "Файл и промпт пользователя о том, что с ним сделать")
    @PostMapping(value = "/analyze", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<AnalyzeFileResponseDto> analyze(@RequestPart("file") MultipartFile file,
            @RequestPart("prompt") String prompt);
}
