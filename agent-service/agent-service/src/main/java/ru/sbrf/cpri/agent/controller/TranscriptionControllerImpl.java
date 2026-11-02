package ru.sbrf.cpri.agent.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import ru.sbrf.cpri.agent.api.controller.TranscriptionController;
import ru.sbrf.cpri.agent.api.dto.TranscribeAudioResponseDto;
import ru.sbrf.cpri.agent.service.TranscriptionService;

@RestController("transcriptionController")
@RequiredArgsConstructor
@Validated
public class TranscriptionControllerImpl implements TranscriptionController {

    private final TranscriptionService service;

    @Override
    public ResponseEntity<TranscribeAudioResponseDto> transcribe(MultipartFile audio) {
        return ResponseEntity.ok(TranscribeAudioResponseDto.builder().text(service.transcribe(audio)).build());
    }
}
