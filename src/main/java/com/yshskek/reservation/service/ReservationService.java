package com.yshskek.reservation.service;

import com.yshskek.reservation.domain.Member;
import com.yshskek.reservation.domain.Reservation;
import com.yshskek.reservation.domain.ReservationStatus;
import com.yshskek.reservation.domain.TimeSlot;
import com.yshskek.reservation.exception.BusinessException;
import com.yshskek.reservation.exception.ErrorCode;
import com.yshskek.reservation.repository.MemberRepository;
import com.yshskek.reservation.repository.ReservationRepository;
import com.yshskek.reservation.repository.TimeSlotRepository;
import com.yshskek.reservation.web.dto.ReservationDto;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final MemberRepository memberRepository;

    public ReservationService(ReservationRepository reservationRepository,
                              TimeSlotRepository timeSlotRepository,
                              MemberRepository memberRepository) {
        this.reservationRepository = reservationRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.memberRepository = memberRepository;
    }

    /**
     * 진료 시간 한 칸을 예약한다.
     *
     * TimeSlot을 비관적 락으로 읽어, 남은 자리 확인과 증가를 한 번에 한 요청만 하게 한다.
     * 중복 예약 확인도 락을 얻은 뒤에 해야 같은 보호자의 동시 요청을 막을 수 있다.
     */
    @Transactional
    public ReservationDto.Response reserve(ReservationDto.CreateRequest request) {
        Member member = memberRepository.findById(request.memberId())
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
        TimeSlot slot = timeSlotRepository.findByIdForUpdate(request.timeSlotId())
                .orElseThrow(() -> new BusinessException(ErrorCode.TIME_SLOT_NOT_FOUND));

        if (reservationRepository.existsByMemberIdAndTimeSlotIdAndStatus(
                member.getId(), slot.getId(), ReservationStatus.CONFIRMED)) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESERVATION);
        }

        slot.reserveSeat();
        Reservation saved = reservationRepository.save(
                new Reservation(member, slot, request.childName()));
        return ReservationDto.Response.from(saved);
    }

    @Transactional
    public ReservationDto.Response cancel(Long reservationId, Long memberId) {
        Reservation reservation = reservationRepository.findByIdForUpdate(reservationId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));
        // 자리 수를 바꾸기 전에 TimeSlot도 잠근다. 같은 트랜잭션이라 reservation.getTimeSlot()과 같은 객체다.
        timeSlotRepository.findByIdForUpdate(reservation.getTimeSlot().getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.TIME_SLOT_NOT_FOUND));
        reservation.cancel(memberId);
        return ReservationDto.Response.from(reservation);
    }

    public List<ReservationDto.Response> findMyReservations(Long memberId) {
        if (!memberRepository.existsById(memberId)) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
        return reservationRepository.findAllByMemberIdWithSlot(memberId).stream()
                .map(ReservationDto.Response::from)
                .toList();
    }
}
