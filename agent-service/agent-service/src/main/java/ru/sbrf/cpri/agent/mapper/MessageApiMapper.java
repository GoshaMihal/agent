package ru.sbrf.cpri.agent.mapper;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import ru.sbrf.cpri.agent.api.dto.ErrorDto;
import ru.sbrf.cpri.agent.api.dto.GetMessageStatusResponseDto;
import ru.sbrf.cpri.agent.api.dto.MessageResponseDto;
import ru.sbrf.cpri.agent.api.dto.MessageResultDto;
import ru.sbrf.cpri.agent.api.dto.OptionDto;
import ru.sbrf.cpri.agent.api.dto.StepDto;
import ru.sbrf.cpri.agent.domain.dto.MessageDto;
import ru.sbrf.cpri.agent.domain.model.HistoryEntry;
import ru.sbrf.cpri.agent.domain.model.MessageResult;
import ru.sbrf.cpri.agent.domain.model.MessageStatusView;
import ru.sbrf.cpri.agent.domain.model.OptionView;
import ru.sbrf.cpri.agent.domain.model.StepView;
import ru.sbrf.cpri.agent.enums.ErrorCode;

/** Domain → API для сообщений, шагов и результата. */
@Mapper(config = DefaultMapperConfig.class)
public interface MessageApiMapper {

    @Mapping(target = "messageId", source = "message.id")
    @Mapping(target = "sessionId", source = "message.sessionId")
    @Mapping(target = "status", source = "message.status")
    @Mapping(target = "result", source = "message.result")
    @Mapping(target = "error", source = "message")
    GetMessageStatusResponseDto toDto(MessageStatusView view);

    StepDto toDto(StepView step);

    MessageResultDto toDto(MessageResult result);

    OptionDto toDto(OptionView option);

    MessageResponseDto toDto(HistoryEntry entry);

    List<MessageResponseDto> toHistory(List<HistoryEntry> entries);

    /**
     * Ошибка есть только у сообщения со статусом FAILED. Пользователю отдаётся фиксированный текст по коду: подробности
     * (адреса сервисов, тексты исключений) остаются в базе и логах.
     */
    default ErrorDto error(MessageDto message) {
        if (message.getErrorCode() == null) {
            return null;
        }
        return ErrorDto.builder().code(message.getErrorCode().name()).message(userText(message.getErrorCode())).build();
    }

    private static String userText(ErrorCode code) {
        return switch (code) {
            case MODEL_UNAVAILABLE -> "Модель сейчас недоступна. Повторите, пожалуйста, сообщение позже.";
            case STUCK -> "Сообщение не удалось обработать вовремя. Повторите, пожалуйста, позже.";
            case STEP_FAILED -> "Не удалось выполнить действие. Повторите, пожалуйста, сообщение позже.";
        };
    }
}
