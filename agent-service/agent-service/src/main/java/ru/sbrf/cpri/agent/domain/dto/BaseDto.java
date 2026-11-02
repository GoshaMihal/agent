package ru.sbrf.cpri.agent.domain.dto;

import java.time.Instant;
import java.util.UUID;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/** Общие поля Domain DTO — прокси {@link ru.sbrf.cpri.agent.domain.entity.BaseEntity}. */
@Data
@NoArgsConstructor
@SuperBuilder(toBuilder = true)
public abstract class BaseDto {

    private UUID id;
    private Boolean isDeleted;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private String updatedBy;
}
