package com.yshskek.reservation.domain;

import com.yshskek.reservation.exception.BusinessException;
import com.yshskek.reservation.exception.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.time.LocalDateTime;

/** 보호자가 진료 시간 한 칸을 예약한 기록 */
@Entity
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id")
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "time_slot_id")
    private TimeSlot timeSlot;

    @Column(nullable = false, length = 50)
    private String childName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReservationStatus status;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected Reservation() {
    }

    public Reservation(Member member, TimeSlot timeSlot, String childName) {
        this.member = member;
        this.timeSlot = timeSlot;
        this.childName = childName;
        this.status = ReservationStatus.CONFIRMED;
        this.createdAt = LocalDateTime.now();
    }

    /** 본인 예약만, 한 번만 취소할 수 있다. 취소하면 자리를 돌려준다. */
    public void cancel(Long requesterId) {
        if (!member.getId().equals(requesterId)) {
            throw new BusinessException(ErrorCode.NOT_RESERVATION_OWNER);
        }
        if (status == ReservationStatus.CANCELED) {
            throw new BusinessException(ErrorCode.ALREADY_CANCELED);
        }
        status = ReservationStatus.CANCELED;
        timeSlot.releaseSeat();
    }

    public Long getId() {
        return id;
    }

    public Member getMember() {
        return member;
    }

    public TimeSlot getTimeSlot() {
        return timeSlot;
    }

    public String getChildName() {
        return childName;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
