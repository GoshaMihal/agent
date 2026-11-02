package ru.sbrf.cpri.agent.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;
import java.util.UUID;
import ru.sbrf.cpri.agent.enums.MessageRole;
import ru.sbrf.cpri.agent.enums.MessageStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/** Сообщение пользователя и итог его обработки агентом. */
@Getter
@Setter
@ToString
@NoArgsConstructor
@Entity
@Table(name = "messages", schema = "agent")
public class Message extends BaseEntity {

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MessageRole role;

    @Column(columnDefinition = "text")
    private String text;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MessageStatus status;

    private String intent;

    /** Путь обработки после распознавания намерения: DIALOG, RESUME, QUESTION, EXECUTION. */
    private String flow;

    /** Шаги основной цепочки сообщения (json-массив имён), фиксируется после detect_intent. */
    @Column(columnDefinition = "text")
    private String plan;

    /** Индекс шага основной цепочки, после которого идёт цикл по элементам. */
    @Column(name = "loop_index")
    private Integer loopIndex;

    /** Итог сообщения (json {@link ru.sbrf.cpri.agent.domain.model.MessageResult}). */
    @Column(columnDefinition = "text")
    private String result;

    @Column(name = "error_code")
    private String errorCode;

    @Column(name = "error_text", columnDefinition = "text")
    private String errorText;

    @Column(name = "finished_at")
    private Instant finishedAt;
}
