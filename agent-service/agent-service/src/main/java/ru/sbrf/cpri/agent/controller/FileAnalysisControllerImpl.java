package ru.sbrf.cpri.agent.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import ru.sbrf.cpri.agent.api.controller.FileAnalysisController;
import ru.sbrf.cpri.agent.api.dto.AnalyzeFileResponseDto;
import ru.sbrf.cpri.agent.service.FileAnalysisService;

@RestController("fileAnalysisController")
@RequiredArgsConstructor
@Validated
public class FileAnalysisControllerImpl implements FileAnalysisController {

    private final FileAnalysisService service;

    @Override
    public ResponseEntity<AnalyzeFileResponseDto> analyze(MultipartFile file, String prompt) {
        return ResponseEntity.ok(AnalyzeFileResponseDto.builder().text(service.analyze(file, prompt)).build());
    }
}
