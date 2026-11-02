package ru.sbrf.cpri.agent.api.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import ru.sbrf.cpri.agent.api.dto.CreateSessionRequestDto;
import ru.sbrf.cpri.agent.api.dto.CreateSessionResultDto;
import ru.sbrf.cpri.agent.api.dto.SessionResponseDto;

/** Сессии чата: создать по свободному тексту, список, удалить. */
@Tag(name = "Сессии")
@RequestMapping("/api/v2/sessions")
public interface SessionController {

    @Operation(summary = "Создать сессию по свободному тексту",
            description = "201 с sessionId, task и messageId, либо 200 с уточняющим вопросом, если задача не определена")
    @PostMapping
    ResponseEntity<CreateSessionResultDto> create(@RequestHeader(AuthHeaders.EMPLOYEE_NUMBER) String employeeNumber,
            @Valid @RequestBody CreateSessionRequestDto request);

    @Operation(summary = "Список сессий пользователя")
    @GetMapping
    ResponseEntity<List<SessionResponseDto>> list(@RequestHeader(AuthHeaders.EMPLOYEE_NUMBER) String employeeNumber);

    @Operation(summary = "Удалить сессию", description = "409, если сессия занята обработкой сообщения")
    @DeleteMapping("/{sessionId}")
    ResponseEntity<Void> delete(@RequestHeader(AuthHeaders.EMPLOYEE_NUMBER) String employeeNumber,
            @PathVariable UUID sessionId);
}
