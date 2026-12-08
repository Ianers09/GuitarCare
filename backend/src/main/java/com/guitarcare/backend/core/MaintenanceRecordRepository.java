package com.guitarcare.backend.core;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MaintenanceRecordRepository extends JpaRepository<MaintenanceRecord, UUID> {
    Page<MaintenanceRecord> findAllByOwnerIdAndGuitarId(UUID ownerId, UUID guitarId, Pageable pageable);

    Page<MaintenanceRecord> findAllByOwnerId(UUID ownerId, Pageable pageable);

    Optional<MaintenanceRecord> findByIdAndOwnerId(UUID id, UUID ownerId);

    List<MaintenanceRecord> findAllByGuitarIdAndActivityTypeIgnoreCaseAndActivityDate(UUID guitarId, String activityType, LocalDate activityDate);

    long countByOwnerId(UUID ownerId);

    @Query("select min(r.activityDate) from MaintenanceRecord r where r.guitar.id = :guitarId")
    LocalDate earliestActivityDate(@Param("guitarId") UUID guitarId);

    /** Rows of [guitarId, recordCount, lastActivityDate] for the given guitars. */
    @Query("select r.guitar.id, count(r), max(r.activityDate) from MaintenanceRecord r where r.guitar.id in :ids group by r.guitar.id")
    List<Object[]> statsForGuitars(@Param("ids") Collection<UUID> guitarIds);
}
