package com.yshskek.reservation.web;

import com.yshskek.reservation.service.ClinicService;
import com.yshskek.reservation.web.dto.ClinicDto;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/clinics")
public class ClinicController {

    private final ClinicService clinicService;

    public ClinicController(ClinicService clinicService) {
        this.clinicService = clinicService;
    }

    @PostMapping
    public ResponseEntity<ClinicDto.Response> register(@Valid @RequestBody ClinicDto.CreateRequest request) {
        ClinicDto.Response response = clinicService.register(request);
        return ResponseEntity.created(URI.create("/api/clinics/" + response.id())).body(response);
    }

    @PostMapping("/{clinicId}/slots")
    public ResponseEntity<ClinicDto.SlotResponse> openSlot(
            @PathVariable Long clinicId, @Valid @RequestBody ClinicDto.CreateSlotRequest request) {
        ClinicDto.SlotResponse response = clinicService.openSlot(clinicId, request);
        return ResponseEntity.created(URI.create("/api/clinics/" + clinicId + "/slots/" + response.id()))
                .body(response);
    }

    @GetMapping("/{clinicId}/slots")
    public List<ClinicDto.SlotResponse> findSlots(
            @PathVariable Long clinicId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return clinicService.findSlots(clinicId, date);
    }
}
