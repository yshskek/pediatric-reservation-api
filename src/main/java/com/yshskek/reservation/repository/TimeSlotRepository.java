package com.yshskek.reservation.repository;

import com.yshskek.reservation.domain.TimeSlot;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface TimeSlotRepository extends JpaRepository<TimeSlot, Long> {

    /** 행을 잠그고 읽는다(select ... for update). 트랜잭션이 끝날 때까지 다른 요청은 기다린다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TimeSlot t where t.id = :id")
    Optional<TimeSlot> findByIdForUpdate(Long id);

    boolean existsByClinicIdAndStartAt(Long clinicId, LocalDateTime startAt);

    List<TimeSlot> findByClinicIdAndStartAtBetweenOrderByStartAt(
            Long clinicId, LocalDateTime from, LocalDateTime to);
}
