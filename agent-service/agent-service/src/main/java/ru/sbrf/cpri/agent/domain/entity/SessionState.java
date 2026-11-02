package ru.sbrf.cpri.agent.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/** Состояние задачи сессии. */
@Getter
@Setter
@ToString
@NoArgsConstructor
@Entity
@Table(name = "session_state", schema = "agent")
public class SessionState extends BaseEntity {

    @Column(name = "session_id", nullable = false, unique = true)
    private UUID sessionId;

    /** Собранные данные по этапам (json). */
    @Column(columnDefinition = "text")
    private String data;

    @Column(name = "pending_question", columnDefinition = "text")
    private String pendingQuestion;

    @Column(name = "suspended_loop", columnDefinition = "text")
    private String suspendedLoop;

    @Column(columnDefinition = "text")
    private String flags;
}
