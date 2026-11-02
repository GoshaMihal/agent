package ru.sbrf.cpri.agent.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.util.UUID;
import ru.sbrf.cpri.agent.enums.ItemStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/** Элемент цикла по частям одного сообщения. */
@Getter
@Setter
@ToString
@NoArgsConstructor
@Entity
@Table(name = "message_items", schema = "agent")
public class MessageItem extends BaseEntity {

    @Column(name = "message_id", nullable = false)
    private UUID messageId;

    @Column(name = "item_index", nullable = false)
    private Integer itemIndex;

    /** Вид элемента: по нему выбирается цепочка шагов. */
    @Column(nullable = false)
    private String kind;

    @Column(columnDefinition = "text")
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ItemStatus status;

    @Column(name = "clarification_attempts", nullable = false)
    private Integer clarificationAttempts;
}
