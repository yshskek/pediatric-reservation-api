package com.yshskek.reservation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yshskek.reservation.domain.Clinic;
import com.yshskek.reservation.domain.Member;
import com.yshskek.reservation.domain.ReservationStatus;
import com.yshskek.reservation.domain.TimeSlot;
import com.yshskek.reservation.exception.BusinessException;
import com.yshskek.reservation.exception.ErrorCode;
import com.yshskek.reservation.repository.ClinicRepository;
import com.yshskek.reservation.repository.MemberRepository;
import com.yshskek.reservation.repository.TimeSlotRepository;
import com.yshskek.reservation.web.dto.ReservationDto;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ReservationServiceTest {

    @Autowired ReservationService reservationService;
    @Autowired MemberRepository memberRepository;
    @Autowired ClinicRepository clinicRepository;
    @Autowired TimeSlotRepository timeSlotRepository;

    Member mom;
    Member dad;
    Clinic clinic;

    @BeforeEach
    void setUp() {
        mom = memberRepository.save(new Member("김엄마", "01011112222"));
        dad = memberRepository.save(new Member("이아빠", "01033334444"));
        clinic = clinicRepository.save(new Clinic("튼튼소아과", "서울시 구로구"));
    }

    private TimeSlot slotWithCapacity(int capacity) {
        return timeSlotRepository.save(
                new TimeSlot(clinic, LocalDateTime.of(2030, 1, 10, 10, 0), capacity));
    }

    private ReservationDto.CreateRequest request(Member member, TimeSlot slot) {
        return new ReservationDto.CreateRequest(member.getId(), slot.getId(), "아기");
    }

    @Test
    @DisplayName("예약하면 진료 시간의 예약 인원이 1 늘어난다")
    void reserve() {
        TimeSlot slot = slotWithCapacity(2);

        ReservationDto.Response response = reservationService.reserve(request(mom, slot));

        assertThat(response.status()).isEqualTo(ReservationStatus.CONFIRMED);
        assertThat(response.clinicName()).isEqualTo("튼튼소아과");
        assertThat(slot.getReservedCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("정원이 찬 진료 시간은 예약할 수 없다")
    void rejectWhenFull() {
        TimeSlot slot = slotWithCapacity(1);
        reservationService.reserve(request(mom, slot));

        assertThatThrownBy(() -> reservationService.reserve(request(dad, slot)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SLOT_FULL);
    }

    @Test
    @DisplayName("같은 보호자가 같은 진료 시간을 두 번 예약할 수 없다")
    void rejectDuplicate() {
        TimeSlot slot = slotWithCapacity(3);
        reservationService.reserve(request(mom, slot));

        assertThatThrownBy(() -> reservationService.reserve(request(mom, slot)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_RESERVATION);
    }

    @Test
    @DisplayName("예약을 취소하면 자리가 돌아와 다른 보호자가 예약할 수 있다")
    void cancelReleasesSeat() {
        TimeSlot slot = slotWithCapacity(1);
        ReservationDto.Response reserved = reservationService.reserve(request(mom, slot));

        ReservationDto.Response canceled = reservationService.cancel(reserved.id(), mom.getId());
        ReservationDto.Response next = reservationService.reserve(request(dad, slot));

        assertThat(canceled.status()).isEqualTo(ReservationStatus.CANCELED);
        assertThat(next.status()).isEqualTo(ReservationStatus.CONFIRMED);
        assertThat(slot.getReservedCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("다른 사람의 예약은 취소할 수 없다")
    void rejectCancelByOthers() {
        TimeSlot slot = slotWithCapacity(1);
        ReservationDto.Response reserved = reservationService.reserve(request(mom, slot));

        assertThatThrownBy(() -> reservationService.cancel(reserved.id(), dad.getId()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NOT_RESERVATION_OWNER);
    }

    @Test
    @DisplayName("이미 취소한 예약은 다시 취소할 수 없다")
    void rejectDoubleCancel() {
        TimeSlot slot = slotWithCapacity(1);
        ReservationDto.Response reserved = reservationService.reserve(request(mom, slot));
        reservationService.cancel(reserved.id(), mom.getId());

        assertThatThrownBy(() -> reservationService.cancel(reserved.id(), mom.getId()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ALREADY_CANCELED);
    }

    @Test
    @DisplayName("취소한 뒤에는 같은 진료 시간을 다시 예약할 수 있다")
    void reserveAgainAfterCancel() {
        TimeSlot slot = slotWithCapacity(1);
        ReservationDto.Response reserved = reservationService.reserve(request(mom, slot));
        reservationService.cancel(reserved.id(), mom.getId());

        ReservationDto.Response again = reservationService.reserve(request(mom, slot));

        assertThat(again.status()).isEqualTo(ReservationStatus.CONFIRMED);
    }
}
