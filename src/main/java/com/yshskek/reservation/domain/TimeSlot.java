package com.yshskek.reservation.domain;

import com.yshskek.reservation.exception.BusinessException;
import com.yshskek.reservation.exception.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;

/**
 * 병원의 진료 시간 한 칸. capacity 명까지 예약할 수 있다.
 *
 * reservedCount를 바꾸는 쪽은 TimeSlotRepository.findByIdForUpdate()로 행을 잠그고 읽어야 한다.
 * 그냥 읽으면 동시 요청이 같은 값을 보고 정원을 넘길 수 있다.
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"clinic_id", "start_at"}))
public class TimeSlot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "clinic_id")
    private Clinic clinic;

    @Column(name = "start_at", nullable = false)
    private LocalDateTime startAt;

    @Column(nullable = false)
    private int capacity;

    @Column(nullable = false)
    private int reservedCount;

    protected TimeSlot() {
    }

    public TimeSlot(Clinic clinic, LocalDateTime startAt, int capacity) {
        if (capacity < 1) {
            throw new BusinessException(ErrorCode.INVALID_CAPACITY);
        }
        this.clinic = clinic;
        this.startAt = startAt;
        this.capacity = capacity;
        this.reservedCount = 0;
    }

    public void reserveSeat() {
        if (reservedCount >= capacity) {
            throw new BusinessException(ErrorCode.SLOT_FULL);
        }
        reservedCount++;
    }

    public void releaseSeat() {
        if (reservedCount > 0) {
            reservedCount--;
        }
    }

    public int remainingSeats() {
        return capacity - reservedCount;
    }

    public Long getId() {
        return id;
    }

    public Clinic getClinic() {
        return clinic;
    }

    public LocalDateTime getStartAt() {
        return startAt;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getReservedCount() {
        return reservedCount;
    }
}
