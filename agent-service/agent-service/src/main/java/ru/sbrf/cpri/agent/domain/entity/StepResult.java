package ru.sbrf.cpri.agent.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/** Результат шага: по (message, stepIndex, itemIndex) при повторе пропускаются завершённые шаги. */
@Getter
@Setter
@ToString
@NoArgsConstructor
@Entity
@Table(name = "step_results", schema = "agent")
public class StepResult extends BaseEntity {

    @Column(name = "message_id", nullable = false)
    private UUID messageId;

    /** Порядковый номер результата в сообщении: по нему определяется «последний» шаг. */
    @Column(nullable = false)
    private Integer seq;

    @Column(name = "step_index", nullable = false)
    private Integer stepIndex;

    /** Номер элемента цикла; -1 для шагов вне цикла (NULL в уникальном индексе Postgres не считается значением). */
    @Column(name = "item_index", nullable = false)
    private Integer itemIndex;

    @Column(name = "step_name", nullable = false)
    private String stepName;

    @Column(name = "outcome_kind", nullable = false)
    private String outcomeKind;

    @Column(name = "negative_kind")
    private String negativeKind;

    @Column(nullable = false)
    private Integer attempt;

    /** Исход шага целиком (json). */
    @Column(columnDefinition = "text")
    private String result;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;
}
