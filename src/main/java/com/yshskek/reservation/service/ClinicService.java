package com.yshskek.reservation.service;

import com.yshskek.reservation.domain.Clinic;
import com.yshskek.reservation.domain.TimeSlot;
import com.yshskek.reservation.exception.BusinessException;
import com.yshskek.reservation.exception.ErrorCode;
import com.yshskek.reservation.repository.ClinicRepository;
import com.yshskek.reservation.repository.TimeSlotRepository;
import com.yshskek.reservation.web.dto.ClinicDto;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ClinicService {

    private final ClinicRepository clinicRepository;
    private final TimeSlotRepository timeSlotRepository;

    public ClinicService(ClinicRepository clinicRepository, TimeSlotRepository timeSlotRepository) {
        this.clinicRepository = clinicRepository;
        this.timeSlotRepository = timeSlotRepository;
    }

    @Transactional
    public ClinicDto.Response register(ClinicDto.CreateRequest request) {
        Clinic saved = clinicRepository.save(new Clinic(request.name(), request.address()));
        return ClinicDto.Response.from(saved);
    }

    @Transactional
    public ClinicDto.SlotResponse openSlot(Long clinicId, ClinicDto.CreateSlotRequest request) {
        Clinic clinic = clinicRepository.findById(clinicId)
                .orElseThrow(() -> new BusinessException(ErrorCode.CLINIC_NOT_FOUND));
        if (timeSlotRepository.existsByClinicIdAndStartAt(clinicId, request.startAt())) {
            throw new BusinessException(ErrorCode.DUPLICATE_TIME_SLOT);
        }
        TimeSlot saved = timeSlotRepository.save(
                new TimeSlot(clinic, request.startAt(), request.capacity()));
        return ClinicDto.SlotResponse.from(saved);
    }

    public List<ClinicDto.SlotResponse> findSlots(Long clinicId, LocalDate date) {
        if (!clinicRepository.existsById(clinicId)) {
            throw new BusinessException(ErrorCode.CLINIC_NOT_FOUND);
        }
        return timeSlotRepository
                .findByClinicIdAndStartAtBetweenOrderByStartAt(
                        clinicId, date.atStartOfDay(), date.plusDays(1).atStartOfDay().minusNanos(1))
                .stream()
                .map(ClinicDto.SlotResponse::from)
                .toList();
    }
}
