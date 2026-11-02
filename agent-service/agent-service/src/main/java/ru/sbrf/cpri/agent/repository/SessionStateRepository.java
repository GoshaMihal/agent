package ru.sbrf.cpri.agent.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;
import ru.sbrf.cpri.agent.domain.entity.SessionState;

@Repository
public interface SessionStateRepository extends JpaRepository<SessionState, UUID>, JpaSpecificationExecutor<SessionState> {

    Optional<SessionState> findBySessionId(UUID sessionId);
}
