package com.yshskek.reservation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yshskek.reservation.exception.BusinessException;
import com.yshskek.reservation.exception.ErrorCode;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TimeSlotTest {

    private final Clinic clinic = new Clinic("튼튼소아과", "서울시 구로구");
    private final LocalDateTime startAt = LocalDateTime.of(2030, 1, 10, 10, 0);

    @Test
    @DisplayName("정원까지 예약하면 남은 자리가 0이 된다")
    void reserveUntilFull() {
        TimeSlot slot = new TimeSlot(clinic, startAt, 2);

        slot.reserveSeat();
        slot.reserveSeat();

        assertThat(slot.remainingSeats()).isZero();
    }

    @Test
    @DisplayName("정원이 찬 진료 시간은 더 예약할 수 없다")
    void rejectWhenFull() {
        TimeSlot slot = new TimeSlot(clinic, startAt, 1);
        slot.reserveSeat();

        assertThatThrownBy(slot::reserveSeat)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SLOT_FULL);
    }

    @Test
    @DisplayName("자리를 돌려주면 다시 예약할 수 있다")
    void releaseSeat() {
        TimeSlot slot = new TimeSlot(clinic, startAt, 1);
        slot.reserveSeat();

        slot.releaseSeat();

        assertThat(slot.remainingSeats()).isEqualTo(1);
    }

    @Test
    @DisplayName("정원이 1명 미만이면 진료 시간을 만들 수 없다")
    void rejectInvalidCapacity() {
        assertThatThrownBy(() -> new TimeSlot(clinic, startAt, 0))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_CAPACITY);
    }
}
