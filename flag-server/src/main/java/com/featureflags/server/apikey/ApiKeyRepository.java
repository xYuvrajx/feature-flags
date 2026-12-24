package com.featureflags.server.apikey;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ApiKeyRepository extends JpaRepository<ApiKey, Long> {

    List<ApiKey> findByProjectIdOrderByCreatedAtDesc(Long projectId);

    Optional<ApiKey> findByIdAndProjectId(Long id, Long projectId);

    Optional<ApiKey> findByKeyHashAndRevokedAtIsNull(String keyHash);

    boolean existsByIdAndRevokedAtIsNull(Long id);
}
