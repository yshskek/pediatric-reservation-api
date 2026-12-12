package com.yshskek.reservation.repository;

import com.yshskek.reservation.domain.Reservation;
import com.yshskek.reservation.domain.ReservationStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    /** 같은 예약을 동시에 취소하지 못하도록 행을 잠그고 읽는다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reservation r where r.id = :id")
    Optional<Reservation> findByIdForUpdate(Long id);

    boolean existsByMemberIdAndTimeSlotIdAndStatus(
            Long memberId, Long timeSlotId, ReservationStatus status);

    long countByTimeSlotIdAndStatus(Long timeSlotId, ReservationStatus status);

    /** 목록에서 병원 이름까지 쓰므로 한 번에 가져와 N+1 조회를 막는다. */
    @Query("""
            select r from Reservation r
            join fetch r.timeSlot t
            join fetch t.clinic
            where r.member.id = :memberId
            order by t.startAt
            """)
    List<Reservation> findAllByMemberIdWithSlot(Long memberId);
}
