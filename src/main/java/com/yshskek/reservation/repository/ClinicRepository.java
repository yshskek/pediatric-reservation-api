package com.yshskek.reservation.repository;

import com.yshskek.reservation.domain.Clinic;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClinicRepository extends JpaRepository<Clinic, Long> {
}
