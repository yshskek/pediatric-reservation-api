package com.yshskek.reservation.web.dto;

import com.yshskek.reservation.domain.Reservation;
import com.yshskek.reservation.domain.ReservationStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public final class ReservationDto {

    private ReservationDto() {
    }

    public record CreateRequest(
            @NotNull Long memberId,
            @NotNull Long timeSlotId,
            @NotBlank String childName) {
    }

    public record CancelRequest(@NotNull Long memberId) {
    }

    public record Response(
            Long id, Long memberId, Long timeSlotId, String clinicName,
            LocalDateTime startAt, String childName, ReservationStatus status) {
        public static Response from(Reservation r) {
            return new Response(
                    r.getId(), r.getMember().getId(), r.getTimeSlot().getId(),
                    r.getTimeSlot().getClinic().getName(), r.getTimeSlot().getStartAt(),
                    r.getChildName(), r.getStatus());
        }
    }
}
