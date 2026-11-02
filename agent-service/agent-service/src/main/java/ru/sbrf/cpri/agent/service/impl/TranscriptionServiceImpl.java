package ru.sbrf.cpri.agent.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.sbrf.cpri.agent.exceptions.BadRequestException;
import ru.sbrf.cpri.agent.service.TranscriptionService;
import ru.sbrf.cpri.agent.service.client.SpeechClientService;

@Service
@RequiredArgsConstructor
public class TranscriptionServiceImpl implements TranscriptionService {

    private final SpeechClientService speech;

    @Override
    public String transcribe(MultipartFile audio) {
        if (audio == null || audio.isEmpty()) {
            throw new BadRequestException("Аудио пусто");
        }
        return speech.transcribe(audio);
    }
}
