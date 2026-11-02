package ru.sbrf.cpri.agent.controller;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RestController;
import ru.sbrf.cpri.agent.api.controller.MessageController;
import ru.sbrf.cpri.agent.api.dto.GetMessageStatusResponseDto;
import ru.sbrf.cpri.agent.api.dto.MessageResponseDto;
import ru.sbrf.cpri.agent.api.dto.SendMessageRequestDto;
import ru.sbrf.cpri.agent.api.dto.SendMessageResponseDto;
import ru.sbrf.cpri.agent.mapper.MessageApiMapper;
import ru.sbrf.cpri.agent.service.MessageService;

@RestController("messageController")
@RequiredArgsConstructor
@Validated
public class MessageControllerImpl implements MessageController {

    private final MessageService messageService;
    private final MessageApiMapper mapper;

    @Override
    public ResponseEntity<SendMessageResponseDto> send(String employeeNumber, UUID sessionId, SendMessageRequestDto request) {
        UUID messageId = messageService.accept(employeeNumber, sessionId, request.getText()).getId();
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(SendMessageResponseDto.builder().messageId(messageId).build());
    }

    @Override
    public ResponseEntity<GetMessageStatusResponseDto> status(String employeeNumber, UUID sessionId, UUID messageId) {
        return ResponseEntity.ok(mapper.toDto(messageService.status(employeeNumber, sessionId, messageId)));
    }

    @Override
    public ResponseEntity<List<MessageResponseDto>> history(String employeeNumber, UUID sessionId) {
        return ResponseEntity.ok(mapper.toHistory(messageService.history(employeeNumber, sessionId)));
    }
}
