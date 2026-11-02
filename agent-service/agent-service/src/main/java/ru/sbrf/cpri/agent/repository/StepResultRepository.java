package ru.sbrf.cpri.agent.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;
import ru.sbrf.cpri.agent.domain.entity.StepResult;

@Repository
public interface StepResultRepository extends JpaRepository<StepResult, UUID>, JpaSpecificationExecutor<StepResult> {

    Optional<StepResult> findByMessageIdAndStepIndexAndItemIndex(UUID messageId, Integer stepIndex, Integer itemIndex);

    List<StepResult> findByMessageIdOrderBySeqAsc(UUID messageId);

    int countByMessageId(UUID messageId);
}
