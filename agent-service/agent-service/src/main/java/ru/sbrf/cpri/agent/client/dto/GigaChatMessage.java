package ru.sbrf.cpri.agent.client.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.Builder;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
/** Сообщение чата GigaChat. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class GigaChatMessage {
    private String role;
    private String content;
    private List<String> attachments;

    @JsonProperty("function_call")
    private GigaChatFunctionCall functionCall;

    public static GigaChatMessage system(String content) {
        return GigaChatMessage.builder().role("system").content(content).build();
    }

    public static GigaChatMessage user(String content) {
        return GigaChatMessage.builder().role("user").content(content).build();
    }

    public static GigaChatMessage userWithAttachment(String content, String fileId) {
        return GigaChatMessage.builder().role("user").content(content).attachments(List.of(fileId)).build();
    }
}
