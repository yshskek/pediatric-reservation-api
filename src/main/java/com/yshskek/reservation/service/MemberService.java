package com.yshskek.reservation.service;

import com.yshskek.reservation.domain.Member;
import com.yshskek.reservation.exception.BusinessException;
import com.yshskek.reservation.exception.ErrorCode;
import com.yshskek.reservation.repository.MemberRepository;
import com.yshskek.reservation.web.dto.MemberDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class MemberService {

    private final MemberRepository memberRepository;

    public MemberService(MemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    @Transactional
    public MemberDto.Response join(MemberDto.CreateRequest request) {
        String phone = request.phone().replace("-", "");
        if (memberRepository.existsByPhone(phone)) {
            throw new BusinessException(ErrorCode.DUPLICATE_PHONE);
        }
        Member saved = memberRepository.save(new Member(request.name(), phone));
        return MemberDto.Response.from(saved);
    }
}
