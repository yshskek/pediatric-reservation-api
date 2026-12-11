package com.yshskek.reservation.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.yshskek.reservation.domain.Clinic;
import com.yshskek.reservation.domain.Member;
import com.yshskek.reservation.domain.ReservationStatus;
import com.yshskek.reservation.domain.TimeSlot;
import com.yshskek.reservation.repository.ClinicRepository;
import com.yshskek.reservation.repository.MemberRepository;
import com.yshskek.reservation.repository.ReservationRepository;
import com.yshskek.reservation.repository.TimeSlotRepository;
import com.yshskek.reservation.web.dto.ReservationDto;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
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
        Clinic clinic = clinicRepository.save(new Clinic("동시성소아과", "서울시 구로구"));
        TimeSlot slot = timeSlotRepository.save(
                new TimeSlot(clinic, LocalDateTime.of(2030, 1, 10, 10, 0), CAPACITY));
        // 중복 예약 규칙에 걸리지 않도록 보호자를 100명 따로 만든다.
        List<Member> members = new ArrayList<>();
        for (int i = 0; i < REQUESTS; i++) {
            members.add(memberRepository.save(new Member("보호자" + i, "0109000%04d".formatted(i))));
        }

        ExecutorService executor = Executors.newFixedThreadPool(32);
        CountDownLatch done = new CountDownLatch(REQUESTS);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger fail = new AtomicInteger();

        for (Member member : members) {
            executor.submit(() -> {
                try {
                    reservationService.reserve(
                            new ReservationDto.CreateRequest(member.getId(), slot.getId(), "아기"));
                    success.incrementAndGet();
                } catch (Exception e) {
                    fail.incrementAndGet();
                } finally {
                    done.countDown();
                }
            });
        }
        done.await(); // 100개 요청이 모두 끝날 때까지 기다린다.
        executor.shutdown();

        long confirmed = reservationRepository.countByTimeSlotIdAndStatus(
                slot.getId(), ReservationStatus.CONFIRMED);
        int reservedCount = timeSlotRepository.findById(slot.getId()).orElseThrow().getReservedCount();
        System.out.printf("성공 %d, 실패 %d, 예약 행 %d, reservedCount %d%n",
                success.get(), fail.get(), confirmed, reservedCount);

        assertThat(confirmed).isEqualTo(CAPACITY);
        assertThat(reservedCount).isEqualTo(CAPACITY);
    }
}
