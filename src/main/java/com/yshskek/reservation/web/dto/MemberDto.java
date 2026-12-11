package com.yshskek.reservation.web.dto;

import com.yshskek.reservation.domain.Member;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public final class MemberDto {

    private MemberDto() {
    }

    public record CreateRequest(
            @NotBlank String name,
            @NotBlank @Pattern(regexp = "^01[0-9]-?[0-9]{3,4}-?[0-9]{4}$", message = "휴대폰 번호 형식이 아닙니다.")
            String phone) {
    }

    public record Response(Long id, String name, String phone) {
        public static Response from(Member member) {
            return new Response(member.getId(), member.getName(), member.getPhone());
        }
    }
}
