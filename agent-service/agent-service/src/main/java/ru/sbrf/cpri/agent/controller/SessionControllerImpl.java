package ru.sbrf.cpri.agent.controller;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RestController;
import ru.sbrf.cpri.agent.api.controller.SessionController;
import ru.sbrf.cpri.agent.api.dto.CreateSessionRequestDto;
import ru.sbrf.cpri.agent.api.dto.CreateSessionResultDto;
import ru.sbrf.cpri.agent.api.dto.SessionResponseDto;
import ru.sbrf.cpri.agent.domain.model.CreateSessionResult;
import ru.sbrf.cpri.agent.domain.model.CreatedSessionResult;
import ru.sbrf.cpri.agent.mapper.CreateSessionApiMapper;
import ru.sbrf.cpri.agent.mapper.SessionApiMapper;
import ru.sbrf.cpri.agent.service.SessionService;

@RestController("sessionController")
@RequiredArgsConstructor
@Validated
public class SessionControllerImpl implements SessionController {

    private final SessionService sessionService;
    private final CreateSessionApiMapper createMapper;
    private final SessionApiMapper sessionMapper;

    @Override
    public ResponseEntity<CreateSessionResultDto> create(String employeeNumber, CreateSessionRequestDto request) {
        CreateSessionResult result = sessionService.create(employeeNumber, request.getText());
        HttpStatus status = result instanceof CreatedSessionResult ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(createMapper.toDto(result));
    }

    @Override
    public ResponseEntity<List<SessionResponseDto>> list(String employeeNumber) {
        return ResponseEntity.ok(sessionService.list(employeeNumber).stream().map(sessionMapper::toDto).toList());
    }

    @Override
    public ResponseEntity<Void> delete(String employeeNumber, UUID sessionId) {
        sessionService.delete(employeeNumber, sessionId);
        return ResponseEntity.noContent().build();
    }
}
