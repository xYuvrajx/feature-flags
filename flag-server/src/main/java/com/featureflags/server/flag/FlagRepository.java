package com.featureflags.server.flag;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

public interface FlagRepository extends JpaRepository<Flag, Long> {

    @EntityGraph(attributePaths = "configs")
    List<Flag> findByProjectIdOrderByKey(Long projectId);

    // Locks the flag's row until the change commits, so a switch and a rules save on one flag take turns
    // instead of the second overwriting the first. The configs load after the lock, inside the transaction.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Flag> findByIdAndProjectId(Long id, Long projectId);
}
