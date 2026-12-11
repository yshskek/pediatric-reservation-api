package com.yshskek.reservation.repository;

import com.yshskek.reservation.domain.TimeSlot;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TimeSlotRepository extends JpaRepository<TimeSlot, Long> {

    boolean existsByClinicIdAndStartAt(Long clinicId, LocalDateTime startAt);

    List<TimeSlot> findByClinicIdAndStartAtBetweenOrderByStartAt(
            Long clinicId, LocalDateTime from, LocalDateTime to);
}
