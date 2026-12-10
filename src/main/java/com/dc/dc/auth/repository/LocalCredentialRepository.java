package com.dc.dc.auth.repository;

import com.dc.dc.auth.entity.LocalCredential;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LocalCredentialRepository extends JpaRepository<LocalCredential, Long> {

    boolean existsByLoginIdIgnoreCase(String loginId);

    @EntityGraph(attributePaths = "member")
    Optional<LocalCredential> findByLoginIdIgnoreCase(String loginId);
}
