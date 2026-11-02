package ru.sbrf.cpri.agent.api.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import ru.sbrf.cpri.agent.api.dto.GetMessageStatusResponseDto;
import ru.sbrf.cpri.agent.api.dto.MessageResponseDto;
import ru.sbrf.cpri.agent.api.dto.SendMessageRequestDto;
import ru.sbrf.cpri.agent.api.dto.SendMessageResponseDto;

/** Сообщения сессии: отправка (202) и polling статуса. */
@Tag(name = "Сообщения")
@RequestMapping("/api/v2/sessions/{sessionId}/messages")
public interface MessageController {

    @Operation(summary = "Отправить сообщение", description = "202 с messageId, 409 если сессия занята, 410 если задача завершена")
    @PostMapping
    ResponseEntity<SendMessageResponseDto> send(@RequestHeader(AuthHeaders.EMPLOYEE_NUMBER) String employeeNumber,
            @PathVariable UUID sessionId, @Valid @RequestBody SendMessageRequestDto request);

    @Operation(summary = "Статус, шаги и результат сообщения (polling)")
    @GetMapping("/{messageId}")
    ResponseEntity<GetMessageStatusResponseDto> status(@RequestHeader(AuthHeaders.EMPLOYEE_NUMBER) String employeeNumber,
            @PathVariable UUID sessionId, @PathVariable UUID messageId);

    @Operation(summary = "История сообщений сессии")
    @GetMapping
    ResponseEntity<List<MessageResponseDto>> history(@RequestHeader(AuthHeaders.EMPLOYEE_NUMBER) String employeeNumber,
            @PathVariable UUID sessionId);
}
