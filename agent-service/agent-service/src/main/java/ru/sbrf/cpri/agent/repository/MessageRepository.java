package ru.sbrf.cpri.agent.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import ru.sbrf.cpri.agent.enums.MessageStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;
import ru.sbrf.cpri.agent.domain.entity.Message;

@Repository
public interface MessageRepository extends JpaRepository<Message, UUID>, JpaSpecificationExecutor<Message> {

    List<Message> findBySessionIdOrderByCreatedAtAsc(UUID sessionId);

    Optional<Message> findByIdAndSessionId(UUID id, UUID sessionId);

    List<Message> findByStatusInAndUpdatedAtBefore(Collection<MessageStatus> statuses, Instant before);
}
