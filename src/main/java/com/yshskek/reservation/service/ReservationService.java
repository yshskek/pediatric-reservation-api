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
     * 지금은 일반 조회로 TimeSlot을 읽고 남은 자리를 확인한 뒤 증가시킨다.
     * 두 요청이 같은 reservedCount를 동시에 읽으면 둘 다 통과해 정원을 넘길 수 있다.
     * (2주차: 동시 요청 테스트로 이 문제를 재현하고 락으로 해결할 예정)
     */
    @Transactional
    public ReservationDto.Response reserve(ReservationDto.CreateRequest request) {
        Member member = memberRepository.findById(request.memberId())
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
        TimeSlot slot = timeSlotRepository.findById(request.timeSlotId())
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
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));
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
