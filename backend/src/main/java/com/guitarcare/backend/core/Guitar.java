package com.guitarcare.backend.core;

import com.guitarcare.backend.auth.AppUser;
import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "guitars", indexes = @Index(name = "idx_guitars_user_created", columnList = "user_id, created_at"))
public class Guitar {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_guitars_user"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private AppUser owner;

    @Column(nullable = false, length = 100)
    private String brand;

    @Column(nullable = false, length = 120)
    private String model;

    @Column(nullable = false, length = 40)
    private String type;

    @Column(name = "purchase_date")
    private LocalDate purchaseDate;

    @Column(name = "photo_url", length = 1000)
    private String photoUrl;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    /** Deleting a guitar deletes its maintenance history and schedules (JPA cascade + ON DELETE CASCADE in the DB). */
    @OneToMany(mappedBy = "guitar", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<MaintenanceRecord> records = new ArrayList<>();

    @OneToMany(mappedBy = "guitar", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<MaintenanceSchedule> schedules = new ArrayList<>();

    protected Guitar() {}

    public Guitar(AppUser owner, String brand, String model, String type, LocalDate purchaseDate, String photoUrl) {
        this.owner = owner;
        update(brand, model, type, purchaseDate, photoUrl);
    }

    public void update(String brand, String model, String type, LocalDate purchaseDate, String photoUrl) {
        this.brand = brand;
        this.model = model;
        this.type = type;
        this.purchaseDate = purchaseDate;
        this.photoUrl = photoUrl;
    }

    public UUID getId() { return id; }
    public AppUser getOwner() { return owner; }
    public String getBrand() { return brand; }
    public String getModel() { return model; }
    public String getType() { return type; }
    public LocalDate getPurchaseDate() { return purchaseDate; }
    public String getPhotoUrl() { return photoUrl; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public String getDisplayName() { return brand + " " + model; }
}
