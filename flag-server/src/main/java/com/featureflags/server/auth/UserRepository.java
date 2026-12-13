package com.featureflags.server.auth;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

// Spring writes the SQL from the method names: ... WHERE email = ?
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}
