package com.yshskek.reservation.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.yshskek.reservation.domain.Clinic;
import com.yshskek.reservation.domain.Member;
import com.yshskek.reservation.domain.ReservationStatus;
import com.yshskek.reservation.domain.TimeSlot;
import com.yshskek.reservation.exception.ErrorCode;
import com.yshskek.reservation.repository.ClinicRepository;
import com.yshskek.reservation.repository.MemberRepository;
import com.yshskek.reservation.repository.ReservationRepository;
import com.yshskek.reservation.repository.TimeSlotRepository;
import com.yshskek.reservation.web.dto.ReservationDto;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 동시 예약 테스트.
 *
 * @Transactional을 붙이지 않는다. 붙이면 모든 요청이 테스트의 트랜잭션 하나를 나눠 쓰게 되어
 * 실제 서비스처럼 "요청마다 별도 트랜잭션"이 되지 않는다. 대신 데이터는 @AfterEach에서 직접 지운다.
 */
@SpringBootTest
class ReservationConcurrencyTest {

    private static final int CAPACITY = 10;
    private static final int REQUESTS = 100;

    @Autowired ReservationService reservationService;
    @Autowired MemberRepository memberRepository;
    @Autowired ClinicRepository clinicRepository;
    @Autowired TimeSlotRepository timeSlotRepository;
    @Autowired ReservationRepository reservationRepository;

    @AfterEach
    void tearDown() {
        // 외래 키가 있으니 참조하는 쪽(예약)부터 지운다.
        reservationRepository.deleteAllInBatch();
        timeSlotRepository.deleteAllInBatch();
        clinicRepository.deleteAllInBatch();
        memberRepository.deleteAllInBatch();
    }

    @Test
    @DisplayName("정원 10명인 진료 시간에 100명이 동시에 예약해도 10명만 성공해야 한다")
    void concurrentReserve() throws InterruptedException {
        TimeSlot slot = saveSlot();
        // 중복 예약 규칙에 걸리지 않도록 보호자를 100명 따로 만든다.
        List<Runnable> requests = saveMembers(REQUESTS).stream()
                .<Runnable>map(member -> () -> reserve(member, slot))
                .toList();

        List<Exception> errors = runConcurrently(requests);

        assertThat(confirmedCount(slot)).isEqualTo(CAPACITY);
        assertThat(reservedCount(slot)).isEqualTo(CAPACITY);
        assertThat(errors).hasSize(REQUESTS - CAPACITY)
                .extracting("errorCode").containsOnly(ErrorCode.SLOT_FULL);
    }

    @Test
    @DisplayName("같은 보호자가 같은 진료 시간을 동시에 여러 번 예약해도 한 번만 성공해야 한다")
    void concurrentReserveBySameMember() throws InterruptedException {
        TimeSlot slot = saveSlot();
        Member member = saveMembers(1).get(0);

        List<Exception> errors = runConcurrently(Collections.nCopies(20, () -> reserve(member, slot)));

        assertThat(errors).hasSize(19)
                .extracting("errorCode").containsOnly(ErrorCode.DUPLICATE_RESERVATION);
        assertThat(reservedCount(slot)).isEqualTo(1);
    }

    @Test
    @DisplayName("예약 10건을 동시에 취소하면 자리 10개가 모두 돌아와야 한다")
    void concurrentCancel() throws InterruptedException {
        TimeSlot slot = saveSlot();
        List<Runnable> requests = new ArrayList<>();
        for (Member member : saveMembers(CAPACITY)) {
            Long reservationId = reserve(member, slot).id();
            requests.add(() -> reservationService.cancel(reservationId, member.getId()));
        }

        List<Exception> errors = runConcurrently(requests);

        assertThat(errors).isEmpty();
        assertThat(confirmedCount(slot)).isZero();
        assertThat(reservedCount(slot)).isZero();
    }

    @Test
    @DisplayName("같은 예약을 동시에 여러 번 취소해도 한 번만 성공해야 한다")
    void concurrentCancelOfSameReservation() throws InterruptedException {
        TimeSlot slot = saveSlot();
        List<Member> members = saveMembers(CAPACITY);
        List<ReservationDto.Response> reserved = members.stream().map(m -> reserve(m, slot)).toList();
        Runnable cancelFirst = () -> reservationService.cancel(reserved.get(0).id(), members.get(0).getId());

        List<Exception> errors = runConcurrently(Collections.nCopies(20, cancelFirst));

        assertThat(errors).hasSize(19)
                .extracting("errorCode").containsOnly(ErrorCode.ALREADY_CANCELED);
        assertThat(reservedCount(slot)).isEqualTo(CAPACITY - 1);
    }

    /** 요청을 모두 동시에 실행하고, 끝날 때까지 기다린 뒤 발생한 예외를 돌려준다. */
    private List<Exception> runConcurrently(List<Runnable> requests) throws InterruptedException {
        List<Exception> errors = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch done = new CountDownLatch(requests.size());
        ExecutorService executor = Executors.newFixedThreadPool(32);
        for (Runnable request : requests) {
            executor.submit(() -> {
                try {
                    request.run();
                } catch (Exception e) {
                    errors.add(e);
                } finally {
                    done.countDown();
                }
            });
        }
        boolean finished = done.await(30, TimeUnit.SECONDS);
        executor.shutdownNow();
        assertThat(finished).as("30초 안에 모든 요청이 끝나야 한다").isTrue();
        return errors;
    }

    private TimeSlot saveSlot() {
        Clinic clinic = clinicRepository.save(new Clinic("동시성소아과", "서울시 구로구"));
        return timeSlotRepository.save(
                new TimeSlot(clinic, LocalDateTime.of(2030, 1, 10, 10, 0), CAPACITY));
    }

    private List<Member> saveMembers(int count) {
        List<Member> members = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            members.add(memberRepository.save(new Member("보호자" + i, "0109000%04d".formatted(i))));
        }
        return members;
    }

    private ReservationDto.Response reserve(Member member, TimeSlot slot) {
        return reservationService.reserve(
                new ReservationDto.CreateRequest(member.getId(), slot.getId(), "아기"));
    }

    private long confirmedCount(TimeSlot slot) {
        return reservationRepository.countByTimeSlotIdAndStatus(slot.getId(), ReservationStatus.CONFIRMED);
    }

    private int reservedCount(TimeSlot slot) {
        return timeSlotRepository.findById(slot.getId()).orElseThrow().getReservedCount();
    }
}
