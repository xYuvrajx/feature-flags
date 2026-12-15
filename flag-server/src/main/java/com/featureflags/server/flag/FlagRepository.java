package com.featureflags.server.flag;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FlagRepository extends JpaRepository<Flag, Long> {

    @EntityGraph(attributePaths = "configs")
    List<Flag> findByProjectIdOrderByKey(Long projectId);

    @EntityGraph(attributePaths = "configs")
    Optional<Flag> findByIdAndProjectId(Long id, Long projectId);
}
