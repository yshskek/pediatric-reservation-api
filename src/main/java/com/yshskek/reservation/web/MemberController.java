package com.yshskek.reservation.web;

import com.yshskek.reservation.service.MemberService;
import com.yshskek.reservation.service.ReservationService;
import com.yshskek.reservation.web.dto.MemberDto;
import com.yshskek.reservation.web.dto.ReservationDto;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/members")
public class MemberController {

    private final MemberService memberService;
    private final ReservationService reservationService;

    public MemberController(MemberService memberService, ReservationService reservationService) {
        this.memberService = memberService;
        this.reservationService = reservationService;
    }

    @PostMapping
    public ResponseEntity<MemberDto.Response> join(@Valid @RequestBody MemberDto.CreateRequest request) {
        MemberDto.Response response = memberService.join(request);
        return ResponseEntity.created(URI.create("/api/members/" + response.id())).body(response);
    }

    @GetMapping("/{memberId}/reservations")
    public List<ReservationDto.Response> myReservations(@PathVariable Long memberId) {
        return reservationService.findMyReservations(memberId);
    }
}
