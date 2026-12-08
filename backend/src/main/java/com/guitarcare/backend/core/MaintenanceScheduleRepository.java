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

public interface MaintenanceScheduleRepository extends JpaRepository<MaintenanceSchedule, UUID> {
    Page<MaintenanceSchedule> findAllByOwnerId(UUID ownerId, Pageable pageable);

    Page<MaintenanceSchedule> findAllByOwnerIdAndGuitarId(UUID ownerId, UUID guitarId, Pageable pageable);

    Page<MaintenanceSchedule> findAllByOwnerIdAndGuitarIdAndStatus(UUID ownerId, UUID guitarId, ScheduleStatus status, Pageable pageable);

    Page<MaintenanceSchedule> findAllByOwnerIdAndStatus(UUID ownerId, ScheduleStatus status, Pageable pageable);

    Optional<MaintenanceSchedule> findByIdAndOwnerId(UUID id, UUID ownerId);

    @Query("select s from MaintenanceSchedule s join fetch s.guitar where s.id = :id and s.owner.id = :ownerId")
    Optional<MaintenanceSchedule> findWithGuitar(@Param("id") UUID id, @Param("ownerId") UUID ownerId);

    List<MaintenanceSchedule> findAllByGuitarIdAndActivityTypeIgnoreCaseAndDueDateAndStatus(
            UUID guitarId, String activityType, LocalDate dueDate, ScheduleStatus status);

    long countByOwnerIdAndStatus(UUID ownerId, ScheduleStatus status);

    long countByOwnerIdAndStatusAndDueDateBefore(UUID ownerId, ScheduleStatus status, LocalDate date);

    List<MaintenanceSchedule> findTop5ByOwnerIdAndStatusOrderByDueDateAsc(UUID ownerId, ScheduleStatus status);

    /** Rows of [guitarId, nextDueDate] for upcoming schedules of the given guitars. */
    @Query("select s.guitar.id, min(s.dueDate) from MaintenanceSchedule s where s.guitar.id in :ids and s.status = :status group by s.guitar.id")
    List<Object[]> nextDueForGuitars(@Param("ids") Collection<UUID> guitarIds, @Param("status") ScheduleStatus status);
}
