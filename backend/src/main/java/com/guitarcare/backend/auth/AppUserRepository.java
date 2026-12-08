package com.guitarcare.backend.auth;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {
    Optional<AppUser> findByEmail(String email);
    boolean existsByEmail(String email);
    long countByRole(String role);

    @Query("select u from AppUser u where lower(u.fullName) like :q or lower(u.email) like :q")
    Page<AppUser> search(@Param("q") String likePattern, Pageable pageable);
}
