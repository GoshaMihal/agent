package ru.sbrf.cpri.agent.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;
import ru.sbrf.cpri.agent.domain.entity.MessageItem;

@Repository
public interface MessageItemRepository extends JpaRepository<MessageItem, UUID>, JpaSpecificationExecutor<MessageItem> {

    List<MessageItem> findByMessageIdOrderByItemIndexAsc(UUID messageId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update MessageItem i set i.messageId = :to where i.messageId = :from")
    int moveItems(@Param("from") UUID from, @Param("to") UUID to);
}
