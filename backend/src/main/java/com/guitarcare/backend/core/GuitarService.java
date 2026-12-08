package com.guitarcare.backend.core;

import com.guitarcare.backend.auth.AppUserRepository;
import com.guitarcare.backend.common.ApiException;
import com.guitarcare.backend.common.PageResponse;
import com.guitarcare.backend.common.Pages;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

import static com.guitarcare.backend.core.CoreDtos.*;

@Service
public class GuitarService {
    private final GuitarRepository guitars;
    private final MaintenanceRecordRepository records;
    private final MaintenanceScheduleRepository schedules;
    private final AppUserRepository users;
    private final OwnershipGuard guard;

    public GuitarService(GuitarRepository guitars, MaintenanceRecordRepository records, MaintenanceScheduleRepository schedules,
                         AppUserRepository users, OwnershipGuard guard) {
        this.guitars = guitars;
        this.records = records;
        this.schedules = schedules;
        this.users = users;
        this.guard = guard;
    }

    @Transactional(readOnly = true)
    public PageResponse<GuitarResponse> list(UUID ownerId, int page, int size, String query) {
        var pageable = Pages.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        String q = clean(query);
        Page<Guitar> result = q == null ? guitars.findAllByOwnerId(ownerId, pageable)
                : guitars.search(ownerId, "%" + q.toLowerCase(Locale.ROOT).replace("%", "\\%") + "%", pageable);
        return withStats(result);
    }

    @Transactional(readOnly = true)
    public List<GuitarOption> options(UUID ownerId) {
        return guitars.findAllByOwnerId(ownerId, Sort.by("brand", "model")).stream().map(GuitarOption::from).toList();
    }

    @Transactional(readOnly = true)
    public GuitarResponse get(UUID ownerId, UUID id) {
        Guitar guitar = guard.guitar(id, ownerId);
        return withStats(new org.springframework.data.domain.PageImpl<>(List.of(guitar))).content().getFirst();
    }

    @Transactional
    public GuitarResponse create(UUID ownerId, GuitarInput in) {
        String brand = in.brand().trim(), model = in.model().trim();
        rejectDuplicate(ownerId, brand, model, in.purchaseDate(), null);
        Guitar guitar = guitars.save(new Guitar(users.getReferenceById(ownerId), brand, model, in.type(), in.purchaseDate(), clean(in.photoUrl())));
        return GuitarResponse.from(guitar, 0, null, null);
    }

    @Transactional
    public GuitarResponse update(UUID ownerId, UUID id, GuitarInput in) {
        Guitar guitar = guard.guitar(id, ownerId);
        String brand = in.brand().trim(), model = in.model().trim();
        rejectDuplicate(ownerId, brand, model, in.purchaseDate(), id);
        LocalDate earliest = records.earliestActivityDate(id);
        if (in.purchaseDate() != null && earliest != null && in.purchaseDate().isAfter(earliest)) {
            throw ApiException.badRequest("Purchase date cannot be after this guitar's first maintenance record (" + earliest + ").");
        }
        guitar.update(brand, model, in.type(), in.purchaseDate(), clean(in.photoUrl()));
        return get(ownerId, guitars.save(guitar).getId());
    }

    /** Removes the guitar together with all of its maintenance records and schedules in one transaction. */
    @Transactional
    public void delete(UUID ownerId, UUID id) {
        guitars.delete(guard.guitar(id, ownerId));
    }

    private void rejectDuplicate(UUID ownerId, String brand, String model, LocalDate purchaseDate, UUID excludeId) {
        boolean duplicate = guitars.findAllByOwnerIdAndBrandIgnoreCaseAndModelIgnoreCase(ownerId, brand, model).stream()
                .anyMatch(g -> !g.getId().equals(excludeId) && Objects.equals(g.getPurchaseDate(), purchaseDate));
        if (duplicate) throw ApiException.conflict("You already have a " + brand + " " + model + " with the same purchase date.");
    }

    private PageResponse<GuitarResponse> withStats(Page<Guitar> page) {
        List<UUID> ids = page.getContent().stream().map(Guitar::getId).toList();
        Map<UUID, Object[]> recordStats = new HashMap<>();
        Map<UUID, LocalDate> nextDue = new HashMap<>();
        if (!ids.isEmpty()) {
            for (Object[] row : records.statsForGuitars(ids)) recordStats.put((UUID) row[0], row);
            for (Object[] row : schedules.nextDueForGuitars(ids, ScheduleStatus.UPCOMING)) nextDue.put((UUID) row[0], (LocalDate) row[1]);
        }
        return PageResponse.from(page, g -> {
            Object[] stats = recordStats.get(g.getId());
            long count = stats == null ? 0 : ((Number) stats[1]).longValue();
            LocalDate last = stats == null ? null : (LocalDate) stats[2];
            return GuitarResponse.from(g, count, last, nextDue.get(g.getId()));
        });
    }
}
