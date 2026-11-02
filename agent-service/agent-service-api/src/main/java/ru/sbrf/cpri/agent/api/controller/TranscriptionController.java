package ru.sbrf.cpri.agent.api.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import ru.sbrf.cpri.agent.api.dto.TranscribeAudioResponseDto;

/** Транскрибация аудио: без состояния, к сессии не привязана. */
@Tag(name = "Аудио")
@RequestMapping("/api/v2/audio")
public interface TranscriptionController {

    @Operation(summary = "Аудио в текст; дальше фронт отправляет текст сообщением в чат")
    @PostMapping(value = "/transcribe", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<TranscribeAudioResponseDto> transcribe(@RequestPart("file") MultipartFile audio);
}
