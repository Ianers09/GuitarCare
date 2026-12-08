package com.guitarcare.backend.integration;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface GoogleCalendarConnectionRepository extends JpaRepository<GoogleCalendarConnection, UUID> {}
