package ru.sbrf.cpri.agent.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;
import ru.sbrf.cpri.agent.domain.entity.Session;

@Repository
public interface SessionRepository extends JpaRepository<Session, UUID>, JpaSpecificationExecutor<Session> {

    Optional<Session> findByIdAndIsDeletedFalse(UUID id);

    List<Session> findByUserIdAndIsDeletedFalseOrderByCreatedAtDesc(String userId);

    /** Исключение из правила «минимум методов»: захват замка должен быть атомарным условным UPDATE. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Session s set s.activeMessageId = :messageId where s.id = :id and s.activeMessageId is null and s.isDeleted = false")
    int tryLock(@Param("id") UUID id, @Param("messageId") UUID messageId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Session s set s.activeMessageId = null where s.id = :id and s.activeMessageId = :messageId")
    int unlock(@Param("id") UUID id, @Param("messageId") UUID messageId);
}
