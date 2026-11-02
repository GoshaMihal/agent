package ru.sbrf.cpri.agent.client.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
/** Загруженный в GigaChat файл. */
@Data
@NoArgsConstructor
@AllArgsConstructor

public class GigaChatFileResponse {
    private String id;
    private String filename;
    private long bytes;
    private String purpose;
}
