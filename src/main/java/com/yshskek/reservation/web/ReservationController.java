package com.yshskek.reservation.web;

import com.yshskek.reservation.service.ReservationService;
import com.yshskek.reservation.web.dto.ReservationDto;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PostMapping
    public ResponseEntity<ReservationDto.Response> reserve(
            @Valid @RequestBody ReservationDto.CreateRequest request) {
        ReservationDto.Response response = reservationService.reserve(request);
        return ResponseEntity.created(URI.create("/api/reservations/" + response.id())).body(response);
    }

    @PostMapping("/{reservationId}/cancel")
    public ReservationDto.Response cancel(
            @PathVariable Long reservationId, @Valid @RequestBody ReservationDto.CancelRequest request) {
        return reservationService.cancel(reservationId, request.memberId());
    }
}
