package ru.sbrf.cpri.agent.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;
import jakarta.persistence.Version;
import java.util.UUID;
import ru.sbrf.cpri.agent.enums.StageState;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/** Сессия пользователя, привязана к одной задаче. */
@Getter
@Setter
@ToString
@NoArgsConstructor
@Entity
@Table(name = "sessions", schema = "agent")
public class Session extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(name = "task_id", nullable = false)
    private String taskId;

    /** Текущий этап задачи. */
    @Column(nullable = false)
    private String stage;

    @Enumerated(EnumType.STRING)
    @Column(name = "stage_state", nullable = false)
    private StageState stageState;

    /** Замок сессии: меняется только условными UPDATE в репозитории, поэтому save() его не трогает. */
    @Column(name = "active_message_id", updatable = false)
    private UUID activeMessageId;

    @Version
    private Long version;
}
