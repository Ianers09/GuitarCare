package com.guitarcare.backend.core;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GuitarRepository extends JpaRepository<Guitar, UUID> {
    Page<Guitar> findAllByOwnerId(UUID ownerId, Pageable pageable);

    @Query("select g from Guitar g where g.owner.id = :ownerId and (lower(g.brand) like :q or lower(g.model) like :q or lower(g.type) like :q)")
    Page<Guitar> search(@Param("ownerId") UUID ownerId, @Param("q") String likePattern, Pageable pageable);

    List<Guitar> findAllByOwnerId(UUID ownerId, Sort sort);

    Optional<Guitar> findByIdAndOwnerId(UUID id, UUID ownerId);

    List<Guitar> findAllByOwnerIdAndBrandIgnoreCaseAndModelIgnoreCase(UUID ownerId, String brand, String model);

    long countByOwnerId(UUID ownerId);
}
