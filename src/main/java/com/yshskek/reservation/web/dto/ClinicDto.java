package com.yshskek.reservation.web.dto;

import com.yshskek.reservation.domain.Clinic;
import com.yshskek.reservation.domain.TimeSlot;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public final class ClinicDto {

    private ClinicDto() {
    }

    public record CreateRequest(@NotBlank String name, @NotBlank String address) {
    }

    public record Response(Long id, String name, String address) {
        public static Response from(Clinic clinic) {
            return new Response(clinic.getId(), clinic.getName(), clinic.getAddress());
        }
    }

    public record CreateSlotRequest(@NotNull LocalDateTime startAt, @Min(1) int capacity) {
    }

    public record SlotResponse(
            Long id, Long clinicId, LocalDateTime startAt,
            int capacity, int reservedCount, int remainingSeats) {
        public static SlotResponse from(TimeSlot slot) {
            return new SlotResponse(
                    slot.getId(), slot.getClinic().getId(), slot.getStartAt(),
                    slot.getCapacity(), slot.getReservedCount(), slot.remainingSeats());
        }
    }
}
